package com.android.purebilibili.testutil;

import android.system.Os;

import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

/**
 * Robolectric leaves {@code android.system.Os} native calls unshadowed, so a JVM test that
 * atomically replaces a file keeps the source and never creates the target. Mirror the
 * production semantics (atomic replace) with the JDK move implementation.
 */
@Implements(Os.class)
public class ShadowAndroidSystemOs {

    @Implementation
    protected static void rename(String oldPath, String newPath) throws IOException {
        Files.move(
                Paths.get(oldPath),
                Paths.get(newPath),
                StandardCopyOption.REPLACE_EXISTING
        );
    }
}
