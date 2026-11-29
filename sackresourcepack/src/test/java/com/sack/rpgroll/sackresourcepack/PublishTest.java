package com.sack.rpgroll.sackresourcepack;

import com.sack.rpgroll.sackresourcepack.build.BuildEngine;
import com.sack.rpgroll.sackresourcepack.build.BuildResult;
import com.sack.rpgroll.sackresourcepack.distribution.DistributionEngine;
import com.sack.rpgroll.sackresourcepack.validation.ValidationIssue;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Logger;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class PublishTest {

    @Test
    void publishSkipsUploadDistributionAndSuccessCallbackForInvalidResults() throws Exception {
        SackResourcePackPlugin plugin = mock(SackResourcePackPlugin.class, CALLS_REAL_METHODS);
        BuildEngine builds = mock(BuildEngine.class);
        DistributionEngine distribution = mock(DistributionEngine.class);
        Runnable success = mock(Runnable.class);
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
            plugin.publish(success);
        }

        verifyNoInteractions(distribution, success);
        verify(plugin, never()).getServer();
    }

    private static void set(SackResourcePackPlugin plugin, String name, Object value) throws ReflectiveOperationException {
        var field = SackResourcePackPlugin.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(plugin, value);
    }
}
