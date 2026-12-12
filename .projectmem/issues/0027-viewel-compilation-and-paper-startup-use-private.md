# #0027 Viewel compilation and Paper startup use private Gaml instances and register listeners before the first bundle reload. Investigate shared binding and safe startup.

- 2026-12-12T03:22:16Z `issue`: Viewel compilation and Paper startup use private Gaml instances and register listeners before the first bundle reload. Investigate shared binding and safe startup. [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperViewel.java]
- 2026-12-12T03:31:44Z `attempt`: API and Paper tests and Javadocs passed. Published consumer bootstrap hit FoliaLib because the mock plugin had no server for getScheduler(). (partial)
- 2026-12-12T03:32:17Z `attempt`: Mocked the plugin's server in the independent consumer. The published Paper engine passed shared engine identity, generic provider binding counts, nested template injection, callback execution and live lookup checks. (worked)
- 2026-12-12T03:39:19Z `fix`: 52 Gradle tests passed, including BootstrapTest for listener rollback and failed reload. InjectionConsumerTest passed in Gradle metadata and POM-only modes with shared bindings, inline templates and registry lookups. Paper 26.4 build 61 enabled and disabled ViewelTest.
