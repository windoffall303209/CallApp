# Gradle sync fix

This project pins Android Gradle Plugin 8.9.2 and Gradle 8.11.1.

If Android Studio still shows `debugRuntimeClasspathCopy`, open Settings > Build, Execution, Deployment > Build Tools > Gradle and make sure the project uses Gradle 8.11.1 / Gradle wrapper, not Gradle 9.x.

Then do File > Invalidate Caches, delete the project `.gradle` folder if needed, and Sync Project with Gradle Files.
