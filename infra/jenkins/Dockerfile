# Jenkins controller image for the spring-petclinic pipeline.
#
# - Jenkins LTS (runs on Java 21, as required by current Jenkins releases)
# - Temurin JDK 17 for the builds, to match the project's Java version (tool "jdk17")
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

# No setup wizard: users, tools, credentials and the job come from Configuration as Code
ENV JAVA_OPTS="-Djenkins.install.runSetupWizard=false"
ENV CASC_JENKINS_CONFIG=/usr/share/jenkins/ref/casc

COPY --chown=jenkins:jenkins plugins.txt /usr/share/jenkins/ref/plugins.txt
RUN jenkins-plugin-cli --plugin-file /usr/share/jenkins/ref/plugins.txt

COPY --chown=jenkins:jenkins casc/ /usr/share/jenkins/ref/casc/

USER jenkins
