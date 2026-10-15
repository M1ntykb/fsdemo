package com.fsdemo.perf;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("fs_perf_line")
public class FsPerfLine {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Integer periodYear;
    private Long orgId;
    private String lineKey;
    private String rowKind;
    private String sectionCode;
    private String projectId;
    private Integer bizYear;
    private String projectName;
    private String projectNo;
    private String partyA;
    private String regionCode;
    private Integer ageYears;
    private BigDecimal baseAmt;
    private BigDecimal outputRate;
    private BigDecimal outputDeduct;
    private BigDecimal outputAddback;
    private BigDecimal collectionAmt;
    private BigDecimal realizeRate;
    private BigDecimal collectionDeduct;
    private BigDecimal profitRate;
    private BigDecimal profitDeduct;
    private Integer manualOverride;
    private Integer qualityOnly;
    private BigDecimal outputAmt;
    private BigDecimal settledAmt;
    private BigDecimal vatAmt;
    private BigDecimal arAmt;
    private BigDecimal unsettledAmt;
    private BigDecimal costUntransferred;
    private BigDecimal costInc;
    private BigDecimal costDec;
    private BigDecimal priorCostInc;
    private BigDecimal priorCostDec;
    private BigDecimal cashIncome;
    private BigDecimal incomeInc;
    private BigDecimal incomeDec;
    private BigDecimal priorIncomeInc;
    private BigDecimal priorIncomeDec;
    private BigDecimal assessIncome;
    private BigDecimal costTransferred;
    private BigDecimal assessCost;
    private BigDecimal grossMargin;
    private BigDecimal budgetMargin;
    private BigDecimal profitInc;
    private BigDecimal profitDec;
    private BigDecimal priorProfitInc;
    private BigDecimal priorProfitDec;
    private BigDecimal assessProfit;
    private Integer construction;
    private BigDecimal costExcess;
    private BigDecimal bookProfit;
    private BigDecimal allocProfit;
    private BigDecimal priorAllocProfit;
    private Integer adjustSplit;
    private String remark;
    private Integer serialNo;
    private String yearLabel;
    private Integer sortNo;
}
