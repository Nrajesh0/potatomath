#!/usr/bin/env bash
# Run once in Google Cloud Shell as the project IAM administrator.
set -euo pipefail
project=gen-lang-client-0320073518
number=841676341189
repo=1489468904
owner=316475381
pool=potatomath-release
account=github-firestore-rules
email="$account@$project.iam.gserviceaccount.com"
role=potatoFirestoreRules
test "$(gcloud projects describe "$project" --format='value(projectNumber)')" = "$number"
gcloud services enable iam.googleapis.com iamcredentials.googleapis.com sts.googleapis.com firebaserules.googleapis.com --project="$project"

iam() { gcloud iam "$@" --project="$project"; }
if ! iam service-accounts describe "$email" >/dev/null 2>&1; then
  iam service-accounts create "$account" --display-name="Potato Math GitHub rules deployment"
fi
permissions=firebaserules.rulesets.get,firebaserules.rulesets.create,firebaserules.releases.get,firebaserules.releases.update
if iam roles describe "$role" >/dev/null 2>&1; then
  iam roles update "$role" --permissions="$permissions" --stage=GA
else
  iam roles create "$role" --title="Potato Math rules publisher" --permissions="$permissions" --stage=GA
fi
if ! iam workload-identity-pools describe "$pool" --location=global >/dev/null 2>&1; then
  iam workload-identity-pools create "$pool" --location=global --display-name="Potato Math releases"
fi
provider=(--location=global --workload-identity-pool="$pool")
condition="assertion.repository_id=='$repo' && assertion.repository_owner_id=='$owner' && assertion.ref=='refs/heads/main' && assertion.workflow_ref=='Nrajesh0/potatomath/.github/workflows/release.yml@refs/heads/main' && assertion.event_name in ['push','workflow_dispatch']"
verb=create-oidc
if iam workload-identity-pools providers describe github "${provider[@]}" >/dev/null 2>&1; then
  verb=update-oidc
fi
iam workload-identity-pools providers "$verb" github "${provider[@]}" \
  --issuer-uri=https://token.actions.githubusercontent.com \
  --attribute-mapping="google.subject=assertion.sub,attribute.repository_id=assertion.repository_id" \
  --attribute-condition="$condition"
gcloud projects add-iam-policy-binding "$project" --member="serviceAccount:$email" \
  --role="projects/$project/roles/$role" --condition=None --format=none
iam service-accounts add-iam-policy-binding "$email" --role=roles/iam.workloadIdentityUser \
  --member="principalSet://iam.googleapis.com/projects/$number/locations/global/workloadIdentityPools/$pool/attribute.repository_id/$repo" --format=none
echo "GitHub rules deployment authorized. Allow several minutes for IAM propagation."
