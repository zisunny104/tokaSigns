package dev.toka.signs;

import static org.junit.Assert.assertArrayEquals;

import java.util.List;
import org.junit.Test;

public class StatusTextTest {
    @Test public void placeholdersAreFilledAndLinesPadded() {
        var values = new StatusText.Values(20, 3.25, 1, 2, 3, 20, 41.6, 1L << 30, 2L << 30, 3_660_000);
        assertArrayEquals(new String[]{"TPS 20.0 3/20", "42 1024/2048 1:01 {nope}", "", ""},
                StatusText.render(List.of("TPS {tps} {online}/{max}", "{ping} {memory}/{memory-max} {uptime} {nope}"), values));
    }
}
