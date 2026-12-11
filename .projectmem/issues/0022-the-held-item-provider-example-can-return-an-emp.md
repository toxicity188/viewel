# #0022 The held-item provider example can return an empty main-hand stack, which PaperDialogRenderers rejects as an empty item body.

- 2026-12-11T14:20:55Z `issue`: The held-item provider example can return an empty main-hand stack, which PaperDialogRenderers rejects as an empty item body. [docs/schema.md]
- 2026-12-11T14:26:49Z `attempt`: Documented a paper placeholder for an empty hand and exercised the extracted provider through the Paper engine bundle compiler and template render. [docs/schema.md] (worked)
- 2026-12-11T14:26:52Z `fix`: The published held-item provider example uses a paper placeholder for an empty main hand. ReleaseDocumentationTest passed with the extracted example and asserted placeholder construction and all three body entries. [docs/schema.md]
