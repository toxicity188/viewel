# #0005 Canvas async Error wraps its status text and moves both button rows down 9 GUI pixels compared with Loading and Ready

- 2026-12-10T14:50:12Z `issue`: Canvas async Error wraps its status text and moves both button rows down 9 GUI pixels compared with Loading and Ready [docs/design-comparison/06-async-error-pair.jpg]
- 2026-12-10T15:37:08Z `attempt`: Widened the Paper canvas body to accommodate signed pen advances and split async status captions. Coordinate extraction on Paper 26.4 found identical button rectangles in Loading, Ready and Error. (worked)
- 2026-12-10T15:37:12Z `fix`: 26.4 framebuffer measurement now shows zero logical pixels of footer movement across the three async states, previously nine.
