package org.gradle.wrapper;
/** Entry-point adapter only, not the official Gradle wrapper implementation. */
public final class GradleWrapperMain {
    public static void main(String[] args) throws Exception {
        com.workspace.build.VerifiedGradleBootstrap.main(args);
    }
}
