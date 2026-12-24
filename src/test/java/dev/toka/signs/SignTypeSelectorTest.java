package dev.toka.signs;

import org.junit.Test;
import static org.junit.Assert.*;

public class SignTypeSelectorTest {
    @Test public void parsesAllAndOwnTypes(){
        assertNull(SignTypeSelector.parse("all"));
        assertNull(SignTypeSelector.parse("ALL"));
        assertEquals("status",SignTypeSelector.parse("STATUS"));
        assertEquals("scroll",SignTypeSelector.parse("scroll"));
    }
    @Test(expected=IllegalArgumentException.class)
    public void rejectsUnknownTypes(){SignTypeSelector.parse("not-a-type");}
    @Test(expected=IllegalArgumentException.class)
    public void rejectsNumbers(){SignTypeSelector.parse("41");}
}
