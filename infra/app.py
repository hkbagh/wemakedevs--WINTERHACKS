#!/usr/bin/env python3
"""AWS CDK entry point for Late Pass stateful data and compute stacks."""

import os
import aws_cdk as cdk

from stacks.compute_stack import LatePassComputeStack
from stacks.data_stack import LatePassDataStack

app = cdk.App()

env_name = app.node.try_get_context("env") or os.environ.get("LATEPASS_ENV", "dev")
aws_account = os.environ.get("CDK_DEFAULT_ACCOUNT")
aws_region = os.environ.get("CDK_DEFAULT_REGION", "ap-south-1")
cdk_env = cdk.Environment(account=aws_account, region=aws_region) if aws_account else None

data_stack = LatePassDataStack(
    app,
    f"LatePassDataStack-{env_name}",
    env_name=env_name,
    env=cdk_env,
    termination_protection=(env_name == "prod"),
)

LatePassComputeStack(
    app,
    f"LatePassComputeStack-{env_name}",
    env_name=env_name,
    data_stack=data_stack,
    env=cdk_env,
)

app.synth()
