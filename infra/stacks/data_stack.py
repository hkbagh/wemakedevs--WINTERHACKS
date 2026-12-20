"""Stateful Amazon DynamoDB stack for Late Pass."""

import aws_cdk as cdk
from aws_cdk import aws_dynamodb as dynamodb
from constructs import Construct


class LatePassDataStack(cdk.Stack):
    """Provisions the four DynamoDB tables required by Late Pass."""

    def __init__(self, scope: Construct, construct_id: str, *, env_name: str, **kwargs) -> None:
        super().__init__(scope, construct_id, **kwargs)

        removal = cdk.RemovalPolicy.RETAIN if env_name == "prod" else cdk.RemovalPolicy.DESTROY
        delete_protect = env_name == "prod"
        pitr = dynamodb.PointInTimeRecoverySpecification(point_in_time_recovery_enabled=True)

        self.journeys_table = dynamodb.Table(
            self,
            "JourneysTable",
            table_name=f"LatePassJourneys-{env_name}",
            partition_key=dynamodb.Attribute(name="journeyId", type=dynamodb.AttributeType.STRING),
            billing_mode=dynamodb.BillingMode.PAY_PER_REQUEST,
            encryption=dynamodb.TableEncryption.AWS_MANAGED,
            point_in_time_recovery_specification=pitr,
            deletion_protection=delete_protect,
            removal_policy=removal,
        )

        self.journey_updates_table = dynamodb.Table(
            self,
            "JourneyUpdatesTable",
            table_name=f"LatePassJourneyUpdates-{env_name}",
            partition_key=dynamodb.Attribute(name="journeyId", type=dynamodb.AttributeType.STRING),
            sort_key=dynamodb.Attribute(name="updateTimestamp", type=dynamodb.AttributeType.STRING),
            billing_mode=dynamodb.BillingMode.PAY_PER_REQUEST,
            encryption=dynamodb.TableEncryption.AWS_MANAGED,
            point_in_time_recovery_specification=pitr,
            deletion_protection=delete_protect,
            removal_policy=removal,
        )

        self.passes_table = dynamodb.Table(
            self,
            "LatePassesTable",
            table_name=f"LatePassPasses-{env_name}",
            partition_key=dynamodb.Attribute(name="passId", type=dynamodb.AttributeType.STRING),
            billing_mode=dynamodb.BillingMode.PAY_PER_REQUEST,
            encryption=dynamodb.TableEncryption.AWS_MANAGED,
            point_in_time_recovery_specification=pitr,
            deletion_protection=delete_protect,
            removal_policy=removal,
        )

        self.notification_state_table = dynamodb.Table(
            self,
            "NotificationStateTable",
            table_name=f"LatePassNotificationState-{env_name}",
            partition_key=dynamodb.Attribute(name="journeyId", type=dynamodb.AttributeType.STRING),
            billing_mode=dynamodb.BillingMode.PAY_PER_REQUEST,
            encryption=dynamodb.TableEncryption.AWS_MANAGED,
            point_in_time_recovery_specification=pitr,
            deletion_protection=delete_protect,
            removal_policy=removal,
        )
