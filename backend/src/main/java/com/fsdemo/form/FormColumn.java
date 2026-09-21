package com.fsdemo.form;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class FormColumn {
    private String key;
    private String label;
    private String group;
    private String input;
    private boolean editable = true;
    private String formula;
    private List<String> options = new ArrayList<>();
    private int width = 120;
    private int excelIndex;
}
