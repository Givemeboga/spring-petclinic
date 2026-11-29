# Jenkins controller image for the spring-petclinic pipeline.
#
# - Jenkins LTS (runs on Java 21, as required by current Jenkins releases)
# - Temurin JDK 17 for the builds, to match the project's Java version (tool "jdk17")
# - kubectl (checksum verified) for the Deploy to Minikube stage
# - Trivy (checksum verified) for the Trivy image scan stage
# - Docker CLI only: builds talk to the Docker-in-Docker service (see docker-compose.yml),
#   never to the host Docker daemon
# - Plugins from plugins.txt, configuration from casc/ (Jenkins Configuration as Code)
#
# All base images are pinned to an exact version.

FROM eclipse-temurin:17.0.21.1_2-jdk-noble AS jdk17
FROM docker:29.10.1-cli AS dockercli

FROM jenkins/jenkins:2.580.3-lts-jdk21

COPY --from=jdk17 /opt/java/openjdk /opt/java/jdk17
COPY --from=dockercli /usr/local/bin/docker /usr/local/bin/docker

# kubectl for the Deploy to Minikube stage: same minor version as the cluster (v1.37), downloaded
# from the official source and verified against its published SHA-256 before installation.
ARG KUBECTL_VERSION=v1.37.3
ARG KUBECTL_SHA256=9a1b55af2795b25dd288dbef62387db9b5530087ab918d28c6ad067f2e3cb07c
USER root
RUN curl -fsSLo /usr/local/bin/kubectl "https://dl.k8s.io/release/${KUBECTL_VERSION}/bin/linux/amd64/kubectl" \
 && echo "${KUBECTL_SHA256}  /usr/local/bin/kubectl" | sha256sum -c - \
 && chmod 0755 /usr/local/bin/kubectl

# Trivy for the "Trivy image scan" stage, from the official GitHub release, verified against the
# SHA-256 published in the release checksums file before installation.
ARG TRIVY_VERSION=0.76.2
ARG TRIVY_SHA256=bc0fc726e017b8927a62b2d3531d7a84ee01769daf5c99ed866dced54089fdbf
RUN curl -fsSLo /tmp/trivy.tar.gz "https://github.com/aquasecurity/trivy/releases/download/v${TRIVY_VERSION}/trivy_${TRIVY_VERSION}_Linux-64bit.tar.gz" \
 && echo "${TRIVY_SHA256}  /tmp/trivy.tar.gz" | sha256sum -c - \
 && tar -xzf /tmp/trivy.tar.gz -C /usr/local/bin trivy \
 && rm /tmp/trivy.tar.gz \
 && chmod 0755 /usr/local/bin/trivy
USER jenkins

# No setup wizard: users, tools, credentials and the job come from Configuration as Code
ENV JAVA_OPTS="-Djenkins.install.runSetupWizard=false"
ENV CASC_JENKINS_CONFIG=/usr/share/jenkins/ref/casc

COPY --chown=jenkins:jenkins plugins.txt /usr/share/jenkins/ref/plugins.txt
RUN jenkins-plugin-cli --plugin-file /usr/share/jenkins/ref/plugins.txt

COPY --chown=jenkins:jenkins casc/ /usr/share/jenkins/ref/casc/

USER jenkins
