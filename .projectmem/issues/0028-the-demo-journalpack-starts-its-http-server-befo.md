# #0028 The demo JournalPack starts its HTTP server before registering its listener. A registration failure leaks the server because the host never receives the pack.

- 2026-12-12T03:35:07Z `issue`: The demo JournalPack starts its HTTP server before registering its listener. A registration failure leaks the server because the host never receives the pack. [test-plugin/src/main/java/io/github/toxicity188/viewel/demo/JournalPack.java:152]
- 2026-12-12T03:35:40Z `attempt`: JournalPack now closes its HTTP server and listener when startup throws. Initial host setup also releases acquired resources. Reuse the injected binder for the asset catalog on startup and reload. (partial)
- 2026-12-12T03:39:32Z `fix`: JournalPack now calls close on listener startup failure. Shared asset binder passed the demo tests and a clean Paper 26.4 build 61 enable and shutdown with the same 108009-byte pack. HTTP registration failure itself was not simulated.
