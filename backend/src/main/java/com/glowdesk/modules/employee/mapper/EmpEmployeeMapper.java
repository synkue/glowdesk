package com.glowdesk.modules.employee.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.glowdesk.modules.employee.entity.EmpEmployee;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface EmpEmployeeMapper extends BaseMapper<EmpEmployee> {
}
