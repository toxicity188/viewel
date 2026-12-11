# #0019 Canvas notice added an OK footer and dismissed the current dialog before navigation. Keeping the dialog exposed a logical-only Close button.

- 2026-12-11T11:56:47Z `issue`: Canvas notice added an OK footer and dismissed the current dialog before navigation. Keeping the dialog exposed a logical-only Close button. [paper/src/main/java/io/github/toxicity188/viewel/paper/PaperDialogRenderers.java]
- 2026-12-11T11:56:51Z `fix`: Input-free escapable Canvas uses an empty dialog list with after_action NONE. MCTest traced one direct screen replacement per navigation, zero for repeated Stop, and confirmed explicit Close, Escape and native forms on Paper 26.4 build 61.
