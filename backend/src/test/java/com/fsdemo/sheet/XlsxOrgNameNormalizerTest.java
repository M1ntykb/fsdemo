package com.fsdemo.sheet;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class XlsxOrgNameNormalizerTest {

    @Test
    void stripsYearAndTrailingDraftWords() {
        assertEquals("示例单位甲", XlsxOrgNameNormalizer.normalize("2025年示例单位甲考核表-会审稿"));
        assertEquals("示例单位甲", XlsxOrgNameNormalizer.normalize("2026年示例单位甲考核表定稿"));
        assertEquals("示例单位甲", XlsxOrgNameNormalizer.normalize("示例单位甲-修订"));
        assertEquals("示例单位甲", XlsxOrgNameNormalizer.normalize("示例单位甲"));
        assertEquals("示例单位甲", XlsxOrgNameNormalizer.normalize("2025年示例单位甲考核表-1227会审稿"));
    }
}
