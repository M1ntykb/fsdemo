package com.fsdemo.sheet;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SheetDiffTest {

    @Test
    void tracksAmountFieldChange() {
        Map<String, Object> old = new HashMap<>();
        old.put("id", "abc12345xxxx");
        old.put("kind", "UNIT");
        old.put("contractAmt", 120);
        Map<String, Object> next = new HashMap<>(old);
        next.put("contractAmt", 130);
        List<String> diffs = SheetDiff.describe(List.of(old), List.of(next));
        assertTrue(diffs.stream().anyMatch(s -> s.contains("contractAmt") && s.contains("120") && s.contains("130")));
    }

    @Test
    void treatsZeroAndZeroPointZeroAsSame() {
        Map<String, Object> old = new HashMap<>();
        old.put("id", "org-21");
        old.put("kind", "UNIT");
        old.put("costUntransferred", 0);
        Map<String, Object> next = new HashMap<>(old);
        next.put("costUntransferred", 0.0);
        assertTrue(SheetDiff.describe(List.of(old), List.of(next)).isEmpty());
    }
}
