# #0035 Switch Viewel publishing and first-party dependencies to GitHub Packages and upgrade Lexel and Itemel to 1.1.0.

- 2026-12-13T12:56:47Z `issue`: Switch Viewel publishing and first-party dependencies to GitHub Packages and upgrade Lexel and Itemel to 1.1.0. [gradle/libs.versions.toml]
- 2026-12-13T12:58:36Z `attempt`: After the dependency upgrade :api:compileJava failed on the old ItemelGaml package. Four Java files use moved Itemel types. (partial)
- 2026-12-13T13:00:15Z `attempt`: Migrating Itemel imports restored the full build and local publication. The independent consumer failed InjectionConsumerTest at line 155 with Itemel 1.1.0. (partial)
- 2026-12-13T13:01:39Z `attempt`: Updated InjectionConsumerTest to verify nested host adapters at initial binding and after reload. Gradle metadata and POM-only consumer runs passed. Both workflows passed YAML and shell checks and release dry-run selected three libraries. (worked)
- 2026-12-13T13:03:03Z `fix`: Viewel 1.0.0 now resolves Itemel and Lexel 1.1.0 plus gaml 1.0.0 exclusively from GitHub Packages. All 72 module tests reran successfully. Both independent consumer modes, dependency origins, archive and metadata checks, workflow syntax and GitHub publication dry-run passed. No remote or game run.
