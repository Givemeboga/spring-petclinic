#!/usr/bin/env bash
# Smoke tests after a deployment (requirement E09). Exit code 1 if any check fails, so the
# "Smoke tests" stage fails the build.
#
#   scripts/smoke-test.sh BASE_URL [EXPECTED_COMMIT]
#   scripts/smoke-test.sh http://petclinic:30080 a1b2c3d
#
# Checks:
#   1. /actuator/health is UP (waits up to 2 minutes for the application to answer)
#   2. /actuator/health/readiness is UP (the application can reach its database)
#   3. business feature: the owner search returns the seeded owners (data read from MySQL)
#   4. business feature: the veterinarians page lists the seeded veterinarians
#   5. if EXPECTED_COMMIT is given: /actuator/info reports that git commit, i.e. the version just
#      built is the one that answers
set -uo pipefail

BASE_URL="${1:?usage: smoke-test.sh BASE_URL [EXPECTED_COMMIT]}"
BASE_URL="${BASE_URL%/}"
EXPECTED_COMMIT="${2:-}"
failures=0

pass() { echo "PASS  $1"; }
fail() { echo "FAIL  $1"; failures=$((failures + 1)); }
get()  { curl -fsS --max-time 10 "$BASE_URL$1"; }

echo "Smoke tests against $BASE_URL"

# 1. Health, with retries while the application starts
health=""
for _ in $(seq 1 24); do
  health="$(get /actuator/health 2>/dev/null)" && echo "$health" | grep -q '"status":"UP"' && break
  sleep 5
done
if echo "$health" | grep -q '"status":"UP"'; then pass "health is UP"; else fail "health is not UP: ${health:-no answer}"; fi

# 2. Readiness (includes the database connection)
readiness="$(get /actuator/health/readiness 2>/dev/null)"
if echo "$readiness" | grep -q '"status":"UP"'; then pass "readiness is UP (database reachable)"; else fail "readiness is not UP: ${readiness:-no answer}"; fi

# 3. Owner search: HTTP 200 and the seeded owners Betty Davis and Harold Davis
owners="$(get '/owners?lastName=Davis' 2>/dev/null)"
if echo "$owners" | grep -q 'Betty Davis' && echo "$owners" | grep -q 'Harold Davis'; then
  pass "owner search returns the seeded owners"
else
  fail "owner search does not return the seeded owners"
fi

# 4. Veterinarians page lists the seeded veterinarian James Carter
vets="$(get /vets.html 2>/dev/null)"
if echo "$vets" | grep -q 'James Carter'; then pass "veterinarians page lists the seeded veterinarians"; else fail "veterinarians page is wrong"; fi

# 5. Deployed version
if [ -n "$EXPECTED_COMMIT" ]; then
  info="$(get /actuator/info 2>/dev/null)"
  if echo "$info" | grep -q "\"id\":\"$EXPECTED_COMMIT"; then
    pass "deployed version is commit $EXPECTED_COMMIT"
  else
    fail "deployed version is not commit $EXPECTED_COMMIT: ${info:-no answer}"
  fi
fi

if [ "$failures" -gt 0 ]; then
  echo "$failures smoke test(s) failed"
  exit 1
fi
echo "All smoke tests passed"
