# Firestore rules releases

Use the Android Play and Developer Builds workflow on main. The verify option checks the Google identity and reads the active rules without publishing. The rules option deploys Firestore rules only. The android option also runs the signed release workflow. A push to main that changes firestore.rules or firebase.json deploys rules automatically. A version code increase also verifies or deploys rules before Android publication.

The workflow tests against an isolated emulator and runs the Worker checks before using Google credentials. Only the Firebase job can request a GitHub identity token. The Google provider requires the numeric repository and owner IDs, main, the release workflow path and a push or manual dispatch. No private key or Firebase CLI refresh token is stored on GitHub.

## One-time authorization

An administrator for gen-lang-client-0320073518 runs bootstrap.sh in Google Cloud Shell after review. The script creates a dedicated pool, provider, service account and project role. Reserve these names for this repository. The custom role can read and create rulesets and read and update releases in the project. It cannot access player documents. The deployment code targets only the existing named Firestore release specified in firebase.json. It does not manage indexes, deploy the Cloudflare Worker or submit Android builds to Play.

Run verify on main after IAM propagation. To recover a failed deployment, inspect the previous ruleset ID in the job log, revert the offending rules change through Git, and rerun rules on the current main commit. For emergency revocation disable the github provider in the potatomath-release identity pool.
