#!/bin/sh
# One-shot Nexus configuration, run by the nexus-init service at every start.
# Idempotent: each step checks the current state first.
#
#   1. wait until Nexus is writable
#   2. replace the generated admin password with NEXUS_ADMIN_PASSWORD
#   3. disable anonymous access, enable the Docker token realm
#   4. create the "docker-hosted" Docker repository (HTTP connector on port 8082)
#   5. create the "ci-deployer" role and the "jenkins-deployer" user (least privilege:
#      read/write on maven-releases, maven-snapshots and docker-hosted only)
#
# maven-releases and maven-snapshots exist by default in Nexus.
# Required environment: NEXUS_URL, NEXUS_ADMIN_PASSWORD, NEXUS_DEPLOY_PASSWORD
set -eu

DATA=/nexus-data
DEPLOY_USER=jenkins-deployer
ROLE=ci-deployer

api() { # api METHOD PATH [curl args...] -> body on stdout, fails on HTTP >= 400
    method=$1; path=$2; shift 2
    if ! body=$(curl -sS --fail-with-body -u "admin:$NEXUS_ADMIN_PASSWORD" -X "$method" \
            -H "Content-Type: application/json" "$NEXUS_URL$path" "$@"); then
        echo "Nexus API error on $method $path: $body" >&2
        return 1
    fi
    printf '%s' "$body"
}

echo "Waiting for Nexus at $NEXUS_URL ..."
until [ "$(curl -s -o /dev/null -w '%{http_code}' "$NEXUS_URL/service/rest/v1/status/writable")" = "200" ]; do
    sleep 5
done
echo "Nexus is writable"

# 2. Admin password. At first start Nexus writes a random password to admin.password.
if [ -s "$DATA/admin.password" ] \
   && [ "$(curl -s -o /dev/null -w '%{http_code}' -u "admin:$(cat "$DATA/admin.password")" "$NEXUS_URL/service/rest/v1/status/check")" = "200" ]; then
    curl -sS --fail-with-body -u "admin:$(cat "$DATA/admin.password")" -X PUT -H "Content-Type: text/plain" \
        --data-binary "$NEXUS_ADMIN_PASSWORD" "$NEXUS_URL/service/rest/v1/security/users/admin/change-password" >/dev/null
    echo "Generated admin password replaced"
fi
api GET /service/rest/v1/status/check >/dev/null || { echo "Admin login failed"; exit 1; }

# 3. No anonymous access; Docker clients authenticate with the bearer token realm
api PUT /service/rest/v1/security/anonymous \
    -d '{"enabled":false,"userId":"anonymous","realmName":"NexusAuthorizingRealm"}' >/dev/null
api PUT /service/rest/v1/security/realms/active \
    -d '["NexusAuthenticatingRealm","DockerToken"]' >/dev/null
echo "Anonymous access disabled, Docker token realm enabled"

# 4. Docker hosted repository. allow_once: a pushed tag is immutable (tags are unique per build).
if ! api GET /service/rest/v1/repositories/docker-hosted >/dev/null 2>&1; then
    api POST /service/rest/v1/repositories/docker/hosted -d '{
        "name": "docker-hosted",
        "online": true,
        "storage": {"blobStoreName": "default", "strictContentTypeValidation": true, "writePolicy": "allow_once"},
        "docker": {"v1Enabled": false, "forceBasicAuth": true, "httpPort": 8082}
    }' >/dev/null
    echo "Repository docker-hosted created"
fi

# 5. Least-privilege deploy role and user for Jenkins
PRIVILEGES=""
for repo in maven2-maven-releases maven2-maven-snapshots docker-docker-hosted; do
    for action in browse read add edit; do
        PRIVILEGES="$PRIVILEGES\"nx-repository-view-$repo-$action\","
    done
done
ROLE_JSON="{\"id\":\"$ROLE\",\"name\":\"$ROLE\",\"description\":\"CI publishing: Maven releases/snapshots and Docker images\",\"privileges\":[${PRIVILEGES%,}],\"roles\":[]}"
if api GET "/service/rest/v1/security/roles/$ROLE" >/dev/null 2>&1; then
    api PUT "/service/rest/v1/security/roles/$ROLE" -d "$ROLE_JSON" >/dev/null
else
    api POST /service/rest/v1/security/roles -d "$ROLE_JSON" >/dev/null
    echo "Role $ROLE created"
fi

if api GET "/service/rest/v1/security/users?userId=$DEPLOY_USER" | grep -q "\"userId\" *: *\"$DEPLOY_USER\""; then
    # Keep the password in sync with infra/.env
    curl -sS --fail-with-body -u "admin:$NEXUS_ADMIN_PASSWORD" -X PUT -H "Content-Type: text/plain" \
        --data-binary "$NEXUS_DEPLOY_PASSWORD" "$NEXUS_URL/service/rest/v1/security/users/$DEPLOY_USER/change-password" >/dev/null
else
    api POST /service/rest/v1/security/users -d "{
        \"userId\": \"$DEPLOY_USER\", \"firstName\": \"Jenkins\", \"lastName\": \"Deployer\",
        \"emailAddress\": \"jenkins-deployer@petclinic.local\", \"password\": \"$NEXUS_DEPLOY_PASSWORD\",
        \"status\": \"active\", \"roles\": [\"$ROLE\"]
    }" >/dev/null
    echo "User $DEPLOY_USER created"
fi

echo "Nexus configuration done"
