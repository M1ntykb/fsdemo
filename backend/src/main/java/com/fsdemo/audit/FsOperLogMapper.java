package com.fsdemo.audit;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface FsOperLogMapper extends BaseMapper<FsOperLog> {
}
