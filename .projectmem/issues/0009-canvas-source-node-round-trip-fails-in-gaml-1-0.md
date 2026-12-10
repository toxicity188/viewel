# #0009 Canvas source node round-trip fails in gaml 1.0.0 for the flattened widget adapter

- 2026-12-10T17:06:04Z `issue`: Canvas source node round-trip fails in gaml 1.0.0 for the flattened widget adapter [api/src/main/java/io/github/toxicity188/viewel/definition/ViewelGaml.java]
- 2026-12-10T17:14:15Z `fix`: Deep-copy flattened projection nodes when attaching to serialized widget mappings. DeclarationTest and the full Gradle build pass. [api/src/main/java/io/github/toxicity188/viewel/definition/ViewelGaml.java]
