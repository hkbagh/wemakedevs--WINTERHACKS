#!/usr/bin/env python3
"""Validate synthesized CDK IAM policy documents with AWS IAM Access Analyzer."""

from __future__ import annotations

import json
import pathlib
import subprocess
import sys
import tempfile


def extract_policies(template: dict) -> list[tuple[str, str, dict]]:
    extracted: list[tuple[str, str, dict]] = []
    resources = template.get("Resources", {})
    for logical_id, res in resources.items():
        res_type = res.get("Type", "")
        props = res.get("Properties", {})
        if res_type == "AWS::IAM::Policy":
            doc = props.get("PolicyDocument")
            if isinstance(doc, dict):
                extracted.append((logical_id, "IDENTITY_POLICY", doc))
        elif res_type == "AWS::IAM::Role":
            for idx, pol in enumerate(props.get("Policies", [])):
                doc = pol.get("PolicyDocument")
                if isinstance(doc, dict):
                    extracted.append((f"{logical_id}.Policies[{idx}]", "IDENTITY_POLICY", doc))
    return extracted


def has_unresolved_tokens(obj: object) -> bool:
    if isinstance(obj, dict):
        if any(k == "Ref" or k.startswith("Fn::") for k in obj):
            return True
        return any(has_unresolved_tokens(v) for v in obj.values())
    if isinstance(obj, list):
        return any(has_unresolved_tokens(item) for item in obj)
    return False


def replace_cfn_intrinsics(obj: object) -> object:
    """Replace CloudFormation intrinsics with valid dummy ARNs/strings for structural IAM validation."""
    if isinstance(obj, dict):
        if "Fn::If" in obj and isinstance(obj["Fn::If"], list) and len(obj["Fn::If"]) == 3:
            return replace_cfn_intrinsics(obj["Fn::If"][1])
        if any(k == "Ref" or k.startswith("Fn::") for k in obj):
            return "arn:aws:iam::549786922431:role/cdk-placeholder"
        return {k: replace_cfn_intrinsics(v) for k, v in obj.items()}
    if isinstance(obj, list):
        return [replace_cfn_intrinsics(item) for item in obj]
    return obj


def main() -> int:
    cdk_out = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "infra/cdk.out")
    templates = sorted(cdk_out.glob("*.template.json"))
    if not templates:
        print(f"No synthesized templates found in {cdk_out}", file=sys.stderr)
        return 1

    checked = 0
    failures: list[str] = []

    with tempfile.TemporaryDirectory() as tmpdir:
        tmp_path = pathlib.Path(tmpdir)
        for tpl_file in templates:
            tpl = json.loads(tpl_file.read_text(encoding="utf-8"))
            for name, ptype, raw_doc in extract_policies(tpl):
                doc = replace_cfn_intrinsics(raw_doc) if has_unresolved_tokens(raw_doc) else raw_doc
                policy_file = tmp_path / "policy.json"
                policy_file.write_text(json.dumps(doc), encoding="utf-8")

                proc = subprocess.run(
                    [
                        "aws",
                        "accessanalyzer",
                        "validate-policy",
                        "--policy-type",
                        ptype,
                        "--policy-document",
                        f"file://{policy_file}",
                    ],
                    capture_output=True,
                    text=True,
                )
                if proc.returncode != 0:
                    failures.append(f"{tpl_file.name}:{name} -> CLI error: {proc.stderr.strip()}")
                    continue

                findings = json.loads(proc.stdout).get("findings", [])
                blocking = [f for f in findings if f.get("findingType") in {"ERROR", "SECURITY_WARNING"}]
                checked += 1
                if blocking:
                    failures.append(f"{tpl_file.name}:{name} -> {blocking}")

    print(f"Validated {checked} synthesized IAM policy documents via Access Analyzer.")
    if failures:
        for item in failures:
            print(f"BLOCKING FINDING: {item}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
