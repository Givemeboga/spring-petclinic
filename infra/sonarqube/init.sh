#!/bin/sh
# One-shot SonarQube configuration, run by the sonarqube-init service at every start.
# Idempotent: each step checks the current state first.
#
#   1. wait until SonarQube is UP
#   2. replace the default admin/admin password with SONAR_ADMIN_PASSWORD
#   3. create the "petclinic-gate" Quality Gate and make it the default
#   4. create the webhook that tells Jenkins the Quality Gate result
#   5. create the analysis token used by Jenkins and write it to the shared secrets volume
#
# Required environment: SONAR_URL, SONAR_ADMIN_PASSWORD, SONAR_WEBHOOK_SECRET, JENKINS_WEBHOOK_URL
set -eu

SECRETS_DIR=/secrets
TOKEN_FILE="$SECRETS_DIR/jenkins-token"
GATE="petclinic-gate"

api() { # api METHOD PATH [curl args...] -> body on stdout, fails on HTTP >= 400
    method=$1; path=$2; shift 2
    if ! body=$(curl -sS --fail-with-body -u "admin:$SONAR_ADMIN_PASSWORD" -X "$method" "$SONAR_URL$path" "$@"); then
        echo "SonarQube API error on $method $path: $body" >&2
        return 1
    fi
    printf '%s' "$body"
}

echo "Waiting for SonarQube at $SONAR_URL ..."
until curl -sS "$SONAR_URL/api/system/status" 2>/dev/null | grep -q '"status":"UP"'; do
    sleep 5
done
echo "SonarQube is UP"

# 2. Default password. Works only while admin/admin is still valid.
if curl -sS -o /dev/null -w '%{http_code}' -u admin:admin "$SONAR_URL/api/authentication/validate" | grep -q 200 \
   && curl -sS -u admin:admin "$SONAR_URL/api/authentication/validate" | grep -q '"valid":true'; then
    # Password policy: >= 12 characters, upper case, lower case, digit and special character
    if ! out=$(curl -sS --fail-with-body -u admin:admin -X POST "$SONAR_URL/api/users/change_password" \
        --data-urlencode "login=admin" --data-urlencode "previousPassword=admin" \
        --data-urlencode "password=$SONAR_ADMIN_PASSWORD"); then
        echo "Password change refused by SonarQube: $out"
        exit 1
    fi
    echo "Default admin password replaced"
fi
api GET /api/authentication/validate | grep -q '"valid":true' || { echo "Admin login failed"; exit 1; }

# 3. Quality Gate, declarative: the conditions below are re-applied at every start, so the gate in
#    SonarQube always matches this file (conditions on overall code apply from the first analysis).
if ! api GET "/api/qualitygates/show?name=$GATE" >/dev/null 2>&1; then
    api POST /api/qualitygates/create --data-urlencode "name=$GATE" >/dev/null
    echo "Quality Gate $GATE created"
fi
for id in $(api GET "/api/qualitygates/show?name=$GATE" | grep -oE '\{"id":"[^"]+","metric"' | cut -d'"' -f4); do
    api POST /api/qualitygates/delete_condition --data-urlencode "id=$id" >/dev/null
done
# Multi-Quality Rule mode (default) uses software_quality_* ratings, Standard mode the classic ones
if api GET "/api/metrics/search?ps=500" | grep -q '"key":"software_quality_reliability_rating"'; then
    RELIABILITY=software_quality_reliability_rating; SECURITY=software_quality_security_rating
else
    RELIABILITY=reliability_rating; SECURITY=security_rating
fi
for c in "coverage LT 60" "$RELIABILITY GT 1" "$SECURITY GT 1" "duplicated_lines_density GT 3" \
         "new_coverage LT 80" "new_violations GT 0"; do
    set -- $c
    api POST /api/qualitygates/create_condition --data-urlencode "gateName=$GATE" \
        --data-urlencode "metric=$1" --data-urlencode "op=$2" --data-urlencode "error=$3" >/dev/null
done
api POST /api/qualitygates/set_as_default --data-urlencode "name=$GATE" >/dev/null
echo "Quality Gate $GATE applied and set as default"

# 4. Webhook to Jenkins (signed with SONAR_WEBHOOK_SECRET, checked by the Jenkins SonarQube plugin)
#    SonarQube refuses webhook URLs on private addresses (SSRF protection). Jenkins is on the same
#    isolated Docker network, so this protection is disabled for this local instance (documented
#    trade-off in docs/SONARQUBE.md). Only the admin can create webhooks.
api POST /api/settings/set --data-urlencode "key=sonar.validateWebhooks" --data-urlencode "value=false" >/dev/null
if ! api GET /api/webhooks/list | grep -q '"name":"jenkins"'; then
    api POST /api/webhooks/create --data-urlencode "name=jenkins" \
        --data-urlencode "url=$JENKINS_WEBHOOK_URL" --data-urlencode "secret=$SONAR_WEBHOOK_SECRET" >/dev/null
    echo "Webhook to Jenkins created"
fi

# 5. Analysis token for Jenkins: regenerated only if missing or no longer valid
if [ -s "$TOKEN_FILE" ] && curl -sS -u "$(cat "$TOKEN_FILE"):" "$SONAR_URL/api/authentication/validate" | grep -q '"valid":true'; then
    echo "Jenkins token still valid"
else
    api POST /api/user_tokens/revoke --data-urlencode "name=jenkins" >/dev/null 2>&1 || true
    token=$(api POST /api/user_tokens/generate --data-urlencode "name=jenkins" \
        --data-urlencode "type=GLOBAL_ANALYSIS_TOKEN" | sed -E 's/.*"token":"([^"]+)".*/\1/')
    umask 022
    printf '%s' "$token" > "$TOKEN_FILE"
    echo "Jenkins token generated"
fi

echo "SonarQube configuration done"
