package com.fsdemo.sheet;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 人力表表名去掉前导年份和尾部稿次。只做精确匹配前的整理，不猜单位。 */
public final class XlsxOrgNameNormalizer {

    private static final Pattern LEADING_YEAR = Pattern.compile("^\\d{4}\\s*年");
    private static final String[] SUFFIXES = {"考核表", "会审稿", "定稿", "修订", "会审"};
    private static final String[] SEPARATORS = {"-", "—", "－", "_", " "};

    private XlsxOrgNameNormalizer() {
    }

    public static String normalize(String raw) {
        if (raw == null) {
            return "";
        }
        String name = raw.trim();
        Matcher year = LEADING_YEAR.matcher(name);
        if (year.find()) {
            name = name.substring(year.end()).trim();
        }
        boolean changed = true;
        while (changed && !name.isEmpty()) {
            changed = false;
            for (String separator : SEPARATORS) {
                if (name.endsWith(separator)) {
                    name = name.substring(0, name.length() - separator.length()).trim();
                    changed = true;
                }
            }
            for (String suffix : SUFFIXES) {
                if (name.endsWith(suffix)) {
                    name = name.substring(0, name.length() - suffix.length()).trim();
                    changed = true;
                }
            }
            String withoutDate = name.replaceFirst("[-—－_\\s]*\\d{3,8}$", "").trim();
            if (!withoutDate.equals(name)) {
                name = withoutDate;
                changed = true;
            }
        }
        return name;
    }
}
