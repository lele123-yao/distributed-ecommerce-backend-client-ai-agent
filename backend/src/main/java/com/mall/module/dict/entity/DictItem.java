package com.mall.module.dict.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 字典项
 */
@Data
@TableName("dict_item")
public class DictItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    @NotBlank(message = "字典编码不能为空")
    private String typeCode;

    @NotBlank(message = "字典标签不能为空")
    private String itemLabel;

    @NotBlank(message = "字典值不能为空")
    private String itemValue;

    private Integer sort;

    private Integer status;

    private String remark;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
