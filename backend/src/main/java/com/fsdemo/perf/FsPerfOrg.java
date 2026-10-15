package com.fsdemo.perf;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

@Data
@TableName("fs_perf_org")
public class FsPerfOrg {
    public static final String HEADCOUNT_MANUAL = "MANUAL";
    public static final String HEADCOUNT_HR = "HR_IMPORT";

    @TableId(type = IdType.AUTO)
    private Long id;
    private Integer periodYear;
    private Long orgId;
    private BigDecimal adjustInc;
    private BigDecimal adjustDec;
    private BigDecimal adjustNet;
    private BigDecimal cashIncome;
    private BigDecimal netCash;
    private BigDecimal arOpening;
    private BigDecimal arEnding;
    private BigDecimal arIncrease;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal headcount;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal headcountOperator;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal headcountEmployee;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String headcountSource;
    private BigDecimal scaleFactor;
    private BigDecimal initialProfit;
    private BigDecimal profitRate;
    private BigDecimal rateDeduct;
    private BigDecimal arDeduct;
    private BigDecimal costExcessDeduct;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal coverageRate;
    private BigDecimal cashflowDeductRate;
    private BigDecimal cashflowFactor;
    private BigDecimal distributable;
    private BigDecimal adjustedDistributable;
    private BigDecimal managerDeduct;
    private BigDecimal instituteRatioApplied;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal perCapitaProfit;
    private BigDecimal perCapitaWage;
    private BigDecimal wagePool;
    private BigDecimal instituteHold;
    private BigDecimal awardApproved;
    private BigDecimal payableWage;
    private Integer awardEligible;
    /** 全院总表定稿快照。有值时总表优先展示这份数。 */
    private String boardJson;
    /** 全院总表备注说明。 */
    private String boardNote;
}
