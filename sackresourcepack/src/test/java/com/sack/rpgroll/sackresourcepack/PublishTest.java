package com.sack.rpgroll.sackresourcepack;

import com.sack.rpgroll.sackresourcepack.build.BuildEngine;
import com.sack.rpgroll.sackresourcepack.build.BuildResult;
import com.sack.rpgroll.sackresourcepack.distribution.DistributionEngine;
import com.sack.rpgroll.sackresourcepack.validation.ValidationIssue;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class PublishTest {

    @Test
    void publishSkipsUploadDistributionAndSuccessCallbackForInvalidResults() throws Exception {
        SackResourcePackPlugin plugin = mock(SackResourcePackPlugin.class, CALLS_REAL_METHODS);
        BuildEngine builds = mock(BuildEngine.class);
        DistributionEngine distribution = mock(DistributionEngine.class);
        List<Boolean> published = new ArrayList<>();
        doReturn(Logger.getLogger("PublishTest")).when(plugin).getLogger();
        set(plugin, "buildEngine", builds);
        set(plugin, "distributionEngine", distribution);
        set(plugin, "httpPublicUrl", "https://example.invalid/resourcepack.zip");
        set(plugin, "remoteUploadEnabled", true);
        set(plugin, "remoteUploadUrl", "https://example.invalid/upload");

        for (BuildResult result : List.of(
                new BuildResult(null, "a".repeat(40), List.of(ValidationIssue.error("invalid pack")), false,
                        List.of(), List.of()),
                new BuildResult(null, "", List.of(), false, List.of(), List.of()))) {
            doAnswer(invocation -> {
                Consumer<BuildResult> callback = invocation.getArgument(1);
                callback.accept(result);
                return null;
            }).when(builds).buildAsync(eq(false), any());
            plugin.publish(published::add);
        }

        verifyNoInteractions(distribution);
        assertEquals(List.of(false, false), published);
        verify(plugin, never()).getServer();
    }

    /** Tras un /srp rebuild se sirve el ZIP nuevo: quien entre tiene que recibir su SHA-1, no el del anterior. */
    @Test
    void rebuildAnnouncesTheNewZipUnlessItIsHostedElsewhere() throws Exception {
        for (boolean remote : new boolean[] { false, true }) {
            SackResourcePackPlugin plugin = mock(SackResourcePackPlugin.class, CALLS_REAL_METHODS);
            BuildEngine builds = mock(BuildEngine.class);
            DistributionEngine distribution = mock(DistributionEngine.class);
            set(plugin, "buildEngine", builds);
            set(plugin, "distributionEngine", distribution);
            set(plugin, "httpPublicUrl", "https://example.invalid/resourcepack.zip");
            set(plugin, "remoteUploadEnabled", remote);
            BuildResult good = new BuildResult(null, "a".repeat(40), List.of(), false, List.of(), List.of());
            BuildResult bad = new BuildResult(null, "", List.of(), false, List.of(), List.of());
            List<BuildResult> done = new ArrayList<>();
            for (BuildResult result : List.of(good, bad)) {
                doAnswer(invocation -> {
                    Consumer<BuildResult> callback = invocation.getArgument(1);
                    callback.accept(result);
                    return null;
                }).when(builds).buildAsync(eq(true), any());
                plugin.rebuild(true, done::add);
            }

            assertEquals(List.of(good, bad), done);
            if (!remote) {
                verify(distribution).updateCurrentPack("https://example.invalid/resourcepack.zip", good.sha1());
            }
            verifyNoMoreInteractions(distribution);
        }
    }

    private static void set(SackResourcePackPlugin plugin, String name, Object value) throws ReflectiveOperationException {
        var field = SackResourcePackPlugin.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(plugin, value);
    }
}
