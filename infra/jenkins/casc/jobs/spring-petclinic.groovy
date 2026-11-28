// Job DSL: Multibranch Pipeline for the GitHub repository (E02).
// Jenkins discovers every branch, pull request and tag, and runs the Jenkinsfile found in it.
// Builds are triggered by GitHub webhooks (relayed by smee, see docker-compose.yml); the daily
// scan is only a safety net in case a webhook is missed.

multibranchPipelineJob('spring-petclinic') {
    displayName('spring-petclinic')
    description('Spring PetClinic - CI/CD pipeline defined in the Jenkinsfile of each branch.')

    branchSources {
        branchSource {
            source {
                github {
                    id('spring-petclinic-github')
                    repoOwner('Givemeboga')
                    repository('spring-petclinic')
                    repositoryUrl('https://github.com/Givemeboga/spring-petclinic')
                    configuredByUrl(true)
                    credentialsId('github-token')
                    traits {
                        // 1 = branches that are not also filed as pull requests
                        gitHubBranchDiscovery { strategyId(1) }
                        // 1 = build the pull request merged with its target branch
                        gitHubPullRequestDiscovery { strategyId(1) }
                        gitHubTagDiscovery()
                    }
                }
            }
            buildStrategies {
                buildRegularBranches()
                buildChangeRequests {
                    ignoreTargetOnlyChanges(true)
                    ignoreUntrustedChanges(true)
                }
                // Tags pushed in the last 7 days are built automatically (release builds)
                buildTags {
                    atLeastDays('-1')
                    atMostDays('7')
                }
            }
        }
    }

    orphanedItemStrategy {
        discardOldItems {
            numToKeep(10)
        }
    }

    triggers {
        periodicFolderTrigger {
            interval('1d')
        }
    }
}
