package com.fsdemo.form;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class FormSchema {
    private String title;
    private String unit;
    private List<FormMetaField> meta = new ArrayList<>();
    private List<FormColumn> columns = new ArrayList<>();
}
