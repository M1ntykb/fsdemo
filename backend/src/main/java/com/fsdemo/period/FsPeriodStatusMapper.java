package com.fsdemo.period;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface FsPeriodStatusMapper extends BaseMapper<FsPeriodStatus> {
    @Select("SELECT * FROM fs_period_status WHERE period_year=#{year} AND period_month=#{month} AND org_id=#{orgId} FOR UPDATE")
    FsPeriodStatus lockPeriod(@Param("year") int year,@Param("month") int month,@Param("orgId") long orgId);
}
