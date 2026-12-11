# #0021 IntelliJ flagged qualified Adventure keys and intentional integer division while inspecting the new font metrics code.

- 2026-12-11T13:02:09Z `issue`: IntelliJ flagged qualified Adventure keys and intentional integer division while inspecting the new font metrics code. [resource-pack/src/main/java/io/github/toxicity188/viewel/pack/FontReader.java]
- 2026-12-11T13:02:30Z `attempt`: Used namespace and value overloads for literal keys, kept runtime validation with local inspection suppression, and made integer advance rounding explicit. (partial)
- 2026-12-11T13:03:28Z `fix`: IntelliJ no longer reports warnings on the changed font metrics code. Gradle tests and Javadoc pass with runtime key validation and integer advance rounding preserved.
