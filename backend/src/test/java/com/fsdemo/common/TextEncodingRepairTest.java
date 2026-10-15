package com.fsdemo.common;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TextEncodingRepairTest {

    @Test
    void restoresUtf8ReadAsLatin1AndLeavesPlainChinese() {
        String original = "合计";
        String broken = new String(original.getBytes(StandardCharsets.UTF_8), StandardCharsets.ISO_8859_1);
        assertEquals(original, TextEncodingRepair.repair(broken));
        assertEquals("示例工程一", TextEncodingRepair.repair("示例工程一"));
        assertEquals("10", TextEncodingRepair.repair("10"));
    }
}
