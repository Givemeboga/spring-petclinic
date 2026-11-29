/*
 * CI/CD pipeline for spring-petclinic (requirement E02 - Pipeline as Code).
 *
 * Run by a Multibranch Pipeline: Jenkins builds every branch, pull request and tag of the
 * GitHub repository, triggered by GitHub webhooks (see docs/JENKINS.md).
 *
 * Stage order (fixed by the project specification):
 *   checkout -> build -> unit tests -> integration tests -> SonarQube analysis -> Quality Gate
 *   -> OWASP Dependency-Check -> package -> publish to Nexus -> Docker build -> Trivy scan
 *   -> push image -> deploy to Minikube -> smoke tests
 *
 * Rules:
 *   - Declarative pipelines stop at the first failing stage: every later stage is skipped,
 *     so nothing is packaged, published or deployed after a failed check.
 *   - Publishing, pushing and deploying only happen on 'main' or on a tag.
 *   - Stages planned for later milestones are already in place (to keep the order visible in
 *     the stage view) and were switched on milestone by milestone (J1 to J4).
 */
pipeline {
    agent any

    tools {
        // Temurin 17 shipped in the Jenkins image (infra/jenkins/Dockerfile), declared in JCasC
        jdk 'jdk17'
    }

    options {
        // The explicit Checkout stage below does the checkout, so it appears in the stage view
        skipDefaultCheckout(true)
        timestamps()
        // 60 minutes: a full pipeline with the security scans and the deployment takes about 10
        timeout(time: 60, unit: 'MINUTES')
        // Two builds of the same branch never run at the same time
        disableConcurrentBuilds()
        buildDiscarder(logRotator(numToKeepStr: '20', artifactNumToKeepStr: '5'))
    }

    environment {
        // -B: batch mode (non-interactive), -ntp: no download progress noise in the logs
        MAVEN_ARGS = '-B -ntp'
        // Nexus docker-hosted registry. Same address for the Docker-in-Docker daemon used by the
        // builds and for Minikube, so the image name is the same everywhere (see docs/DOCKER.md).
        REGISTRY = 'host.docker.internal:8082'
        IMAGE_NAME = 'spring-petclinic'
    }

    stages {

        stage('Checkout') {
            steps {
                checkout scm
                script {
                    env.GIT_SHORT_SHA = sh(script: 'git rev-parse --short=7 HEAD', returnStdout: true).trim()
                    if (env.TAG_NAME) {
                        // Release build (E07): tag v1.2.0 -> Maven version 1.2.0, published to
                        // maven-releases. The pom is only changed in the build workspace.
                        env.POM_VERSION = env.TAG_NAME.replaceFirst(/^v/, '')
                        sh "./mvnw \$MAVEN_ARGS -q org.codehaus.mojo:versions-maven-plugin:set -DnewVersion=${env.POM_VERSION} -DgenerateBackupPoms=false"
                        env.APP_VERSION = env.POM_VERSION
                    }
                    else {
                        // Version used everywhere for traceability (E03):
                        // <pom version>-<Jenkins build number>-<git short SHA>, e.g. 4.0.0-SNAPSHOT-42-a1b2c3d
                        env.POM_VERSION = readMavenPom(file: 'pom.xml').version
                        env.APP_VERSION = "${env.POM_VERSION}-${env.BUILD_NUMBER}-${env.GIT_SHORT_SHA}"
                    }
                    currentBuild.displayName = "#${env.BUILD_NUMBER} ${env.APP_VERSION}"
                }
                echo "Building ${env.APP_VERSION} from ${env.BRANCH_NAME}"
            }
        }

        stage('Build') {
            steps {
                // Compiles main code and runs the format and nohttp checks (validate phase).
                // build.number goes into the jar manifest and /actuator/info.
                sh './mvnw $MAVEN_ARGS clean compile -Dbuild.number=$BUILD_NUMBER'
            }
        }

        stage('Unit tests') {
            steps {
                // Surefire: *Test / *Tests classes
                sh './mvnw $MAVEN_ARGS test -Dbuild.number=$BUILD_NUMBER'
            }
            post {
                always {
                    junit testResults: 'target/surefire-reports/*.xml', allowEmptyResults: false
                }
            }
        }

        stage('Integration tests') {
            steps {
                // Failsafe: *IT classes against a MySQL Testcontainers database. The container runs
                // in the Docker-in-Docker service (DOCKER_HOST is set on the Jenkins container).
                // test-compile + the Failsafe goals: the unit tests are not run a second time.
                // jacoco:prepare-agent-integration records their coverage in target/jacoco-it.exec.
                // failIfNoTests: finding no *IT class is a failure, never a silent success.
                sh './mvnw $MAVEN_ARGS test-compile jacoco:prepare-agent-integration failsafe:integration-test failsafe:verify -DfailIfNoTests=true -Dbuild.number=$BUILD_NUMBER'
            }
            post {
                always {
                    junit testResults: 'target/failsafe-reports/*.xml', allowEmptyResults: false
                }
            }
        }

        stage('SonarQube analysis') {
            steps {
                // withSonarQubeEnv injects the server URL and the analysis token (Jenkins credential
                // 'sonar-token', masked in the logs). The JaCoCo XML reports of the unit and integration
                // tests are generated first and sent with the analysis (paths set in pom.xml).
                withSonarQubeEnv('sonarqube') {
                    sh '''./mvnw $MAVEN_ARGS jacoco:report jacoco:report-integration \
                          org.sonarsource.scanner.maven:sonar-maven-plugin:sonar \
                          -Dsonar.projectVersion=$APP_VERSION'''
                }
            }
            post {
                always {
                    publishHTML(target: [reportName: 'Coverage - unit tests', reportDir: 'target/site/jacoco',
                                         reportFiles: 'index.html', keepAll: true, alwaysLinkToLastBuild: true,
                                         allowMissing: true])
                    publishHTML(target: [reportName: 'Coverage - integration tests', reportDir: 'target/site/jacoco-it',
                                         reportFiles: 'index.html', keepAll: true, alwaysLinkToLastBuild: true,
                                         allowMissing: true])
                }
            }
        }

        stage('Quality Gate') {
            steps {
                // SonarQube computes the gate in the background and calls Jenkins back through its
                // webhook (/sonarqube-webhook/). A failed gate aborts the pipeline: nothing is
                // packaged, published or deployed.
                timeout(time: 10, unit: 'MINUTES') {
                    waitForQualityGate abortPipeline: true
                }
            }
        }

        stage('OWASP Dependency-Check') {
            steps {
                // Known vulnerabilities (NVD) in the runtime dependencies. failBuildOnCVSS = 7 in pom.xml:
                // any HIGH or CRITICAL finding fails the build. The NVD API key is only exposed as the
                // NVD_API_KEY environment variable (masked); accepted exceptions are in
                // dependency-check-suppressions.xml (reason, owner, expiry date).
                withCredentials([string(credentialsId: 'nvd-api-key', variable: 'NVD_API_KEY')]) {
                    sh './mvnw $MAVEN_ARGS org.owasp:dependency-check-maven:check'
                }
            }
            post {
                always {
                    publishHTML(target: [reportName: 'OWASP Dependency-Check', reportDir: 'target',
                                         reportFiles: 'dependency-check-report.html', keepAll: true,
                                         alwaysLinkToLastBuild: true, allowMissing: true])
                    archiveArtifacts artifacts: 'target/dependency-check-report.json', allowEmptyArchive: true
                }
            }
        }

        stage('Package') {
            steps {
                // Executable jar with the build number and git commit in its manifest. Tests already
                // ran in the stages above.
                sh './mvnw $MAVEN_ARGS package -DskipTests -Dbuild.number=$BUILD_NUMBER'
                archiveArtifacts artifacts: 'target/spring-petclinic-*.jar', fingerprint: true
            }
        }

        stage('Publish to Nexus') {
            when {
                anyOf { branch 'main'; buildingTag() }
            }
            steps {
                // settings.xml comes from the Config File Provider plugin; the nexus-deployer
                // credential is injected into it only for this step and masked in the logs.
                // main publishes <version>-SNAPSHOT to maven-snapshots, a tag publishes the release
                // version to maven-releases (which refuses to overwrite an existing version).
                // deploy goes through the verify phase: -DskipITs is needed in addition to -DskipTests,
                // Failsafe does not honour -DskipTests here. All tests already ran above.
                configFileProvider([configFile(fileId: 'maven-settings-nexus', variable: 'MAVEN_SETTINGS')]) {
                    sh '''./mvnw $MAVEN_ARGS -s "$MAVEN_SETTINGS" deploy -DskipTests -DskipITs \
                          -Dbuild.number=$BUILD_NUMBER -Dnexus.url=http://nexus:8081'''
                }
            }
        }

        stage('Docker build') {
            steps {
                script {
                    // Tag = build version (<version>-<build>-<sha>, or X.Y.Z for a release tag):
                    // never only 'latest', so every running container can be traced to its build.
                    env.IMAGE = "${env.REGISTRY}/${env.IMAGE_NAME}:${env.APP_VERSION}"
                }
                // The image is built from the jar of the Package stage (the tested artifact).
                // OCI labels record the version, the git commit and the build date.
                sh '''docker build \
                        --build-arg VERSION="$APP_VERSION" \
                        --build-arg REVISION="$GIT_SHORT_SHA" \
                        --build-arg CREATED="$(date -u +%Y-%m-%dT%H:%M:%SZ)" \
                        --tag "$IMAGE" .
                      docker image inspect "$IMAGE" --format "Built {{index .RepoTags 0}} - user {{.Config.User}} - {{.Size}} bytes"'''
            }
        }

        stage('Trivy image scan') {
            steps {
                // Scans the image just built (OS packages of the base image and every jar), before it is
                // pushed. HIGH or CRITICAL -> exit code 1 -> build failed, nothing pushed or deployed.
                // Accepted exceptions: .trivyignore.yaml (reason, owner, expiry date). The full report
                // (all severities) is archived for the record.
                sh '''docker save "$IMAGE" -o image.tar
                      trivy image --input image.tar --scanners vuln --timeout 20m \
                            --format json --output trivy-report.json
                      trivy image --input image.tar --scanners vuln --timeout 20m \
                            --severity HIGH,CRITICAL --exit-code 1 --ignorefile .trivyignore.yaml \
                            --format table'''
            }
            post {
                always {
                    archiveArtifacts artifacts: 'trivy-report.json', allowEmptyArchive: true
                    sh 'rm -f image.tar'
                }
            }
        }

        stage('Push image') {
            when {
                anyOf { branch 'main'; buildingTag() }
            }
            steps {
                // Login with the nexus-deployer credential (masked in the logs), in a temporary Docker
                // config directory that is deleted right after: the password is never kept on disk.
                // docker-hosted is "allow once": an existing tag can never be overwritten.
                withCredentials([usernamePassword(credentialsId: 'nexus-deployer',
                                                  usernameVariable: 'NEXUS_USER', passwordVariable: 'NEXUS_PASSWORD')]) {
                    sh '''export DOCKER_CONFIG="$(mktemp -d)"
                          trap 'docker logout "$REGISTRY" >/dev/null 2>&1; rm -rf "$DOCKER_CONFIG"' EXIT
                          echo "$NEXUS_PASSWORD" | docker login --username "$NEXUS_USER" --password-stdin "$REGISTRY"
                          docker push "$IMAGE"'''
                }
            }
        }

        stage('Deploy to Minikube') {
            when {
                anyOf { branch 'main'; buildingTag() }
            }
            environment {
                // Kubeconfig of the jenkins-deployer service account (namespace petclinic only),
                // written by infra/minikube/setup.sh to a read-only volume
                KUBECONFIG = '/run/secrets/k8s/kubeconfig'
                CHANGE_CAUSE = "Jenkins ${env.JOB_NAME} #${env.BUILD_NUMBER} - ${env.APP_VERSION}"
            }
            steps {
                // scripts/deploy.sh creates the petclinic-db and nexus-registry Secrets from these
                // credentials (values masked, never on a command line), deploys MySQL then the
                // application with the image just pushed, and waits for the rollout. A failed rollout
                // restores the previous version and fails the build.
                withCredentials([
                        usernamePassword(credentialsId: 'petclinic-db', usernameVariable: 'DB_USER', passwordVariable: 'DB_PASSWORD'),
                        string(credentialsId: 'petclinic-db-root', variable: 'DB_ROOT_PASSWORD'),
                        usernamePassword(credentialsId: 'nexus-puller', usernameVariable: 'PULL_USER', passwordVariable: 'PULL_PASSWORD')]) {
                    sh 'bash scripts/deploy.sh'
                }
            }
        }

        stage('Smoke tests') {
            when {
                anyOf { branch 'main'; buildingTag() }
            }
            environment {
                KUBECONFIG = '/run/secrets/k8s/kubeconfig'
            }
            steps {
                // Health, readiness (database), two business pages with seeded data, and the git commit
                // reported by /actuator/info, against the NodePort of the Minikube node on the CI network.
                sh 'bash scripts/smoke-test.sh http://petclinic:30080 "$GIT_SHORT_SHA"'
            }
            post {
                failure {
                    // The new version is deployed but does not work: go back to the previous one
                    sh 'bash scripts/rollback.sh || echo "No previous version to restore"'
                }
            }
        }
    }

    post {
        always {
            // Keep the raw test reports with the build, then free the workspace
            archiveArtifacts artifacts: 'target/surefire-reports/**, target/failsafe-reports/**',
                    allowEmptyArchive: true, fingerprint: false
            // Remove the local image from the Docker-in-Docker daemon (it is in Nexus if it was
            // pushed), so the daemon's disk does not grow with every build
            sh 'if [ -n "$IMAGE" ]; then docker image rm -f "$IMAGE" >/dev/null 2>&1 || true; fi'
            cleanWs()
        }
        success {
            echo "Pipeline succeeded for ${env.APP_VERSION}"
        }
        failure {
            echo "Pipeline FAILED for ${env.APP_VERSION ?: env.BRANCH_NAME}: later stages were skipped"
        }
    }
}
