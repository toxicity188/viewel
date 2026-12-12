# #0032 Running root-only :clean together with publication under Gradle parallelism failed to delete build while verification-repo was being populated. Verify with separate clean and publication as in CI.

- 2026-12-12T05:22:52Z `issue`: Running root-only :clean together with publication under Gradle parallelism failed to delete build while verification-repo was being populated. Verify with separate clean and publication as in CI. [build/verification-repo]
- 2026-12-12T05:23:19Z `attempt`: Documented and ran clean test check build javadoc first, then publishAllPublicationsToVerificationRepository separately. Both Gradle invocations passed. [README.md] (worked)
- 2026-12-12T05:23:21Z `fix`: Run clean and local publication in separate Gradle invocations to avoid concurrent deletion of build/verification-repo. Confirmed clean build, local publication and both remote task dry runs exit 0. [README.md]
