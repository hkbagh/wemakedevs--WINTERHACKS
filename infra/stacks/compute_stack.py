"""Stateless compute, CloudFront + S3 web hosting, SNS alerts, EventBridge Scheduler, and monitoring stack."""

import pathlib
import aws_cdk as cdk
from aws_cdk import (
    aws_cloudfront as cloudfront,
    aws_cloudfront_origins as origins,
    aws_cloudwatch as cloudwatch,
    aws_ec2 as ec2,
    aws_ecs as ecs,
    aws_ecs_patterns as ecs_patterns,
    aws_elasticloadbalancingv2 as elbv2,
    aws_iam as iam,
    aws_kms as kms,
    aws_lambda as lambda_,
    aws_logs as logs,
    aws_s3 as s3,
    aws_s3_deployment as s3deploy,
    aws_scheduler as scheduler,
    aws_secretsmanager as secretsmanager,
    aws_sns as sns,
    aws_sqs as sqs,
)
from constructs import Construct

from stacks.data_stack import LatePassDataStack


class LatePassComputeStack(cdk.Stack):
    """Deploys CloudFront HTTPS, S3 web hosting, ECS Fargate API, Lambda monitor, EventBridge Scheduler, and SNS."""

    def __init__(
        self,
        scope: Construct,
        construct_id: str,
        *,
        env_name: str,
        data_stack: LatePassDataStack,
        **kwargs,
    ) -> None:
        super().__init__(scope, construct_id, **kwargs)

        repo_root = pathlib.Path(__file__).resolve().parents[2]
        backend_dir = str(repo_root / "backend")
        web_dist_dir = repo_root / "apps" / "web" / "dist"
        lambda_dir = str(repo_root / "apps" / "monitor-lambda")
        is_prod = env_name == "prod"
        frontend_url = self.node.try_get_context("frontend_url") or ""
        cors_origins = self.node.try_get_context("cors_origins") or ""
        railway_live_url = self.node.try_get_context("railway_live_url") or ""
        railway_secret_name = self.node.try_get_context("railway_secret_name") or ""

        sns_kms_key = kms.Alias.from_alias_name(self, "AwsSnsKey", "alias/aws/sns")
        alerts_topic = sns.Topic(
            self,
            "LatePassAlertsTopic",
            topic_name=f"latepass-alerts-{env_name}",
            display_name="Late Pass Connection Risk Alerts",
            master_key=sns_kms_key,
        )

        pass_signing_secret = secretsmanager.Secret(
            self,
            "PassSigningSecret",
            description="HMAC-SHA256 signing secret for Late Pass records",
            generate_secret_string=secretsmanager.SecretStringGenerator(
                password_length=48,
                exclude_punctuation=True,
            ),
        )
        monitor_trigger_secret = secretsmanager.Secret(
            self,
            "MonitorTriggerSecret",
            description="Shared secret guarding /api/internal/monitor/run",
            generate_secret_string=secretsmanager.SecretStringGenerator(
                password_length=48,
                exclude_punctuation=True,
            ),
        )

        vpc = ec2.Vpc(self, "LatePassVpc", max_azs=2, nat_gateways=2 if is_prod else 1)

        ecs_env = {
            "SPRING_PROFILES_ACTIVE": "aws",
            "APP_STORAGE_MODE": "dynamodb",
            "AWS_REGION": self.region,
            "DYNAMODB_JOURNEYS_TABLE": data_stack.journeys_table.table_name,
            "DYNAMODB_JOURNEY_UPDATES_TABLE": data_stack.journey_updates_table.table_name,
            "DYNAMODB_PASSES_TABLE": data_stack.passes_table.table_name,
            "DYNAMODB_NOTIFICATION_STATE_TABLE": data_stack.notification_state_table.table_name,
            "SNS_ENABLED": "true",
            "SNS_TOPIC_ARN": alerts_topic.topic_arn,
            "SPRINGDOC_ENABLED": "false",
        }
        if frontend_url:
            ecs_env["FRONTEND_BASE_URL"] = frontend_url
        ecs_env["CORS_ALLOWED_ORIGINS"] = cors_origins or "https://*.cloudfront.net,http://localhost:5173"
        if railway_live_url:
            ecs_env["RAILWAY_STATUS_LIVE_URL"] = railway_live_url

        ecs_secrets = {
            "PASS_SIGNING_SECRET": ecs.Secret.from_secrets_manager(pass_signing_secret),
            "MONITOR_TRIGGER_SECRET": ecs.Secret.from_secrets_manager(monitor_trigger_secret),
        }
        if railway_secret_name:
            railcore_secret = secretsmanager.Secret.from_secret_name_v2(
                self, "RailCoreApiKeySecret", railway_secret_name
            )
            ecs_secrets["RAILWAY_STATUS_API_KEY"] = ecs.Secret.from_secrets_manager(railcore_secret)

        backend_service = ecs_patterns.ApplicationLoadBalancedFargateService(
            self,
            "LatePassBackendService",
            vpc=vpc,
            cpu=512,
            memory_limit_mib=1024,
            desired_count=2 if is_prod else 1,
            min_healthy_percent=100 if is_prod else 50,
            max_healthy_percent=200,
            health_check_grace_period=cdk.Duration.seconds(60),
            circuit_breaker=ecs.DeploymentCircuitBreaker(rollback=True),
            public_load_balancer=True,
            task_image_options=ecs_patterns.ApplicationLoadBalancedTaskImageOptions(
                image=ecs.ContainerImage.from_asset(backend_dir),
                container_port=8080,
                environment=ecs_env,
                secrets=ecs_secrets,
            ),
        )

        backend_service.target_group.configure_health_check(
            path="/health",
            healthy_http_codes="200",
            interval=cdk.Duration.seconds(30),
            timeout=cdk.Duration.seconds(5),
        )
        backend_service.target_group.set_attribute("deregistration_delay.timeout_seconds", "30")
        backend_service.load_balancer.set_attribute("deletion_protection.enabled", "true" if is_prod else "false")

        scaling = backend_service.service.auto_scale_task_count(
            min_capacity=2 if is_prod else 1,
            max_capacity=6 if is_prod else 2,
        )
        scaling.scale_on_cpu_utilization("BackendCpuScaling", target_utilization_percent=70)

        task_role = backend_service.task_definition.task_role
        data_stack.journeys_table.grant_read_write_data(task_role)
        data_stack.journey_updates_table.grant_read_write_data(task_role)
        data_stack.passes_table.grant_read_write_data(task_role)
        data_stack.notification_state_table.grant_read_write_data(task_role)
        alerts_topic.grant_publish(task_role)

        # Private S3 bucket + CloudFront HTTPS distribution for React SPA + reverse-proxied /api/* & /health.
        web_bucket = s3.Bucket(
            self,
            "LatePassWebBucket",
            block_public_access=s3.BlockPublicAccess.BLOCK_ALL,
            encryption=s3.BucketEncryption.S3_MANAGED,
            enforce_ssl=True,
            removal_policy=cdk.RemovalPolicy.RETAIN if is_prod else cdk.RemovalPolicy.DESTROY,
            auto_delete_objects=not is_prod,
        )

        api_origin = origins.LoadBalancerV2Origin(
            backend_service.load_balancer,
            protocol_policy=cloudfront.OriginProtocolPolicy.HTTP_ONLY,
        )
        api_behavior = cloudfront.BehaviorOptions(
            origin=api_origin,
            viewer_protocol_policy=cloudfront.ViewerProtocolPolicy.REDIRECT_TO_HTTPS,
            allowed_methods=cloudfront.AllowedMethods.ALLOW_ALL,
            cache_policy=cloudfront.CachePolicy.CACHING_DISABLED,
            origin_request_policy=cloudfront.OriginRequestPolicy.ALL_VIEWER_EXCEPT_HOST_HEADER,
        )

        spa_rewrite_fn = cloudfront.Function(
            self,
            "SpaRouteRewriteFunction",
            code=cloudfront.FunctionCode.from_inline(
                "function handler(event) {\n"
                "  var req = event.request;\n"
                "  var uri = req.uri;\n"
                "  if (uri !== '/' && uri.indexOf('.') === -1) {\n"
                "    req.uri = '/index.html';\n"
                "  }\n"
                "  return req;\n"
                "}\n"
            ),
            runtime=cloudfront.FunctionRuntime.JS_2_0,
        )

        distribution = cloudfront.Distribution(
            self,
            "LatePassDistribution",
            default_root_object="index.html",
            default_behavior=cloudfront.BehaviorOptions(
                origin=origins.S3BucketOrigin.with_origin_access_control(web_bucket),
                viewer_protocol_policy=cloudfront.ViewerProtocolPolicy.REDIRECT_TO_HTTPS,
                response_headers_policy=cloudfront.ResponseHeadersPolicy.SECURITY_HEADERS,
                function_associations=[
                    cloudfront.FunctionAssociation(
                        function=spa_rewrite_fn,
                        event_type=cloudfront.FunctionEventType.VIEWER_REQUEST,
                    )
                ],
            ),
            additional_behaviors={
                "/api/*": api_behavior,
                "/health": api_behavior,
            },
        )

        if web_dist_dir.exists():
            s3deploy.BucketDeployment(
                self,
                "DeployWebAssets",
                sources=[s3deploy.Source.asset(str(web_dist_dir))],
                destination_bucket=web_bucket,
                distribution=distribution,
                distribution_paths=["/*"],
            )

        lambda_dlq = sqs.Queue(
            self,
            "MonitorLambdaDlq",
            encryption=sqs.QueueEncryption.SQS_MANAGED,
            retention_period=cdk.Duration.days(14),
        )
        monitor_logs = logs.LogGroup(
            self,
            "MonitorLambdaLogs",
            retention=logs.RetentionDays.ONE_MONTH if is_prod else logs.RetentionDays.TWO_WEEKS,
            removal_policy=cdk.RemovalPolicy.RETAIN if is_prod else cdk.RemovalPolicy.DESTROY,
        )

        monitor_fn = lambda_.Function(
            self,
            "MonitorLambda",
            runtime=lambda_.Runtime.PYTHON_3_12,
            handler="handler.lambda_handler",
            code=lambda_.Code.from_asset(lambda_dir),
            timeout=cdk.Duration.seconds(30),
            memory_size=256,
            dead_letter_queue=lambda_dlq,
            log_group=monitor_logs,
            environment={
                "MONITOR_MODE": "backend_trigger",
                "BACKEND_BASE_URL": f"https://{distribution.distribution_domain_name}",
                "MONITOR_TRIGGER_SECRET_ARN": monitor_trigger_secret.secret_arn,
                "DYNAMODB_JOURNEYS_TABLE": data_stack.journeys_table.table_name,
                "DYNAMODB_NOTIFICATION_STATE_TABLE": data_stack.notification_state_table.table_name,
                "SNS_TOPIC_ARN": alerts_topic.topic_arn,
            },
        )

        monitor_trigger_secret.grant_read(monitor_fn)
        data_stack.journeys_table.grant_read_data(monitor_fn)
        data_stack.notification_state_table.grant_read_write_data(monitor_fn)
        alerts_topic.grant_publish(monitor_fn)

        scheduler_role = iam.Role(
            self,
            "MonitorSchedulerRole",
            assumed_by=iam.ServicePrincipal("scheduler.amazonaws.com"),
        )
        monitor_fn.grant_invoke(scheduler_role)

        scheduler_dlq = sqs.Queue(
            self,
            "MonitorSchedulerDlq",
            encryption=sqs.QueueEncryption.SQS_MANAGED,
            retention_period=cdk.Duration.days(14),
        )
        scheduler_dlq.grant_send_messages(scheduler_role)

        scheduler.CfnSchedule(
            self,
            "LatePassMonitorSchedule",
            flexible_time_window=scheduler.CfnSchedule.FlexibleTimeWindowProperty(
                mode="FLEXIBLE",
                maximum_window_in_minutes=1,
            ),
            schedule_expression="rate(5 minutes)",
            target=scheduler.CfnSchedule.TargetProperty(
                arn=monitor_fn.function_arn,
                role_arn=scheduler_role.role_arn,
                retry_policy=scheduler.CfnSchedule.RetryPolicyProperty(
                    maximum_event_age_in_seconds=300,
                    maximum_retry_attempts=2,
                ),
                dead_letter_config=scheduler.CfnSchedule.DeadLetterConfigProperty(
                    arn=scheduler_dlq.queue_arn,
                ),
            ),
        )

        cloudwatch.Alarm(
            self,
            "MonitorLambdaErrorsAlarm",
            metric=monitor_fn.metric_errors(period=cdk.Duration.minutes(5)),
            threshold=1,
            evaluation_periods=1,
        )
        cloudwatch.Alarm(
            self,
            "MonitorLambdaThrottlesAlarm",
            metric=monitor_fn.metric_throttles(period=cdk.Duration.minutes(5)),
            threshold=1,
            evaluation_periods=1,
        )
        cloudwatch.Alarm(
            self,
            "Backend5xxAlarm",
            metric=backend_service.target_group.metrics.http_code_target(
                code=elbv2.HttpCodeTarget.TARGET_5XX_COUNT,
                period=cdk.Duration.minutes(5),
            ),
            threshold=5,
            evaluation_periods=1,
        )
        cloudwatch.Alarm(
            self,
            "BackendUnhealthyHostAlarm",
            metric=backend_service.target_group.metrics.unhealthy_host_count(
                period=cdk.Duration.minutes(1),
            ),
            threshold=1,
            evaluation_periods=2,
        )

        cdk.CfnOutput(self, "PublicHttpsUrl", value=f"https://{distribution.distribution_domain_name}")
        cdk.CfnOutput(self, "AlbBackendUrl", value=f"http://{backend_service.load_balancer.load_balancer_dns_name}")
        cdk.CfnOutput(self, "AlertsTopicArn", value=alerts_topic.topic_arn)
        cdk.CfnOutput(self, "MonitorFunctionArn", value=monitor_fn.function_arn)
