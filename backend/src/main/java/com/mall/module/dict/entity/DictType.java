package com.mall.module.dict.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 字典类型
 */
@Data
@TableName("dict_type")
public class DictType {

    @TableId(type = IdType.AUTO)
    private Long id;

    @NotBlank(message = "字典编码不能为空")
    private String typeCode;

    @NotBlank(message = "字典名称不能为空")
    private String typeName;

    private String remark;

    private Integer status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
