# Siyot release (R8) rules.
#
# The libraries here (CameraX, Compose, ML Kit, Room, DataStore, Coil, Play
# Billing) ship their own consumer rules, so this file only holds what is still
# needed. Our own code uses no reflection, so it needs no keep rules.

# Keep readable crash stack traces (upload mapping.txt to your crash reporter).
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
