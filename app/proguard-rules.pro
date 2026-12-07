# Правила R8 для release-сборки Pixel Solitaire.
# Приложение не использует reflection и внешних SDK, поэтому достаточно
# сохранить номера строк: стектрейсы останутся читаемыми, имена — обфусцируются.

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
