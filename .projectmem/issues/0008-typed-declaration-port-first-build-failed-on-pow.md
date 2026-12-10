# #0008 Typed declaration port first build failed on PowerShell UTF-8 BOM and compiler initialization insertion

- 2026-12-10T16:43:48Z `issue`: Typed declaration port first build failed on PowerShell UTF-8 BOM and compiler initialization insertion [api/src/main/java/io/github/toxicity188/viewel/ViewDefinition.java]
- 2026-12-10T17:01:45Z `fix`: Removed Windows BOM and fixed compiler initialization and typed test callers. Gradle test passes for API, Paper compilation and real profile bundle. [api/src/main/java/io/github/toxicity188/viewel/definition/ViewDefinition.java]
