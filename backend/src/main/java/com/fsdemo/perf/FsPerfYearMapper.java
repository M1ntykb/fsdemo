package com.fsdemo.perf;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface FsPerfYearMapper extends BaseMapper<FsPerfYear> {
    @Select("SELECT * FROM fs_perf_year WHERE period_year=#{year} FOR UPDATE")
    FsPerfYear lockYear(@Param("year") int year);
}
