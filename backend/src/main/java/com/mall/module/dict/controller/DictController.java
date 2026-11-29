package com.mall.module.dict.controller;

import com.mall.common.PageResult;
import com.mall.common.Result;
import com.mall.module.dict.entity.DictItem;
import com.mall.module.dict.entity.DictType;
import com.mall.module.dict.service.DictService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 数据字典管理
 */
@RestController
@RequestMapping("/api/dict")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class DictController {

    private final DictService dictService;

    @GetMapping("/types/page")
    public Result<PageResult<DictType>> pageTypes(@RequestParam(defaultValue = "1") long pageNum,
                                                   @RequestParam(defaultValue = "10") long pageSize,
                                                   @RequestParam(required = false) String keyword) {
        return Result.ok(dictService.pageTypes(pageNum, pageSize, keyword));
    }

    @GetMapping("/types/list")
    public Result<List<DictType>> listTypes() {
        return Result.ok(dictService.listTypes());
    }

    @PostMapping("/types")
    public Result<Void> saveType(@Valid @RequestBody DictType type) {
        dictService.saveType(type);
        return Result.ok("新增成功", null);
    }

    @PutMapping("/types/{id}")
    public Result<Void> updateType(@PathVariable Long id, @Valid @RequestBody DictType type) {
        type.setId(id);
        dictService.updateType(type);
        return Result.ok("修改成功", null);
    }

    @DeleteMapping("/types/{id}")
    public Result<Void> deleteType(@PathVariable Long id) {
        dictService.deleteType(id);
        return Result.ok("删除成功", null);
    }

    @GetMapping("/items")
    public Result<List<DictItem>> listItems(@RequestParam String typeCode) {
        return Result.ok(dictService.listItems(typeCode));
    }

    @GetMapping("/items/page")
    public Result<PageResult<DictItem>> pageItems(@RequestParam(defaultValue = "1") long pageNum,
                                                   @RequestParam(defaultValue = "10") long pageSize,
                                                   @RequestParam(required = false) String typeCode,
                                                   @RequestParam(required = false) String keyword) {
        return Result.ok(dictService.pageItems(pageNum, pageSize, typeCode, keyword));
    }

    @PostMapping("/items")
    public Result<Void> saveItem(@Valid @RequestBody DictItem item) {
        dictService.saveItem(item);
        return Result.ok("新增成功", null);
    }

    @PutMapping("/items/{id}")
    public Result<Void> updateItem(@PathVariable Long id, @Valid @RequestBody DictItem item) {
        item.setId(id);
        dictService.updateItem(item);
        return Result.ok("修改成功", null);
    }

    @DeleteMapping("/items/{id}")
    public Result<Void> deleteItem(@PathVariable Long id) {
        dictService.deleteItem(id);
        return Result.ok("删除成功", null);
    }

    @PostMapping("/items/cache/refresh")
    public Result<Void> refreshCache(@RequestParam String typeCode) {
        dictService.refreshCache(typeCode);
        return Result.ok("缓存已刷新", null);
    }
}
