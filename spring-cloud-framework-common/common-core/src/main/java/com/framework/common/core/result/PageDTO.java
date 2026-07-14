package com.framework.common.core.result;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.List;

/**
 * 分页查询结果 DTO。
 *
 * @param <T> 数据项类型
 * @author framework
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PageDTO<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 当前页码 */
    private long current;

    /** 每页条数 */
    private long size;

    /** 总记录数 */
    private long total;

    /** 总页数 */
    private long pages;

    /** 数据列表 */
    private List<T> records;

    /**
     * 将 MyBatis-Plus 分页结果转换为 PageDTO。
     */
    public static <T> PageDTO<T> of(com.baomidou.mybatisplus.extension.plugins.pagination.Page<T> page) {
        return new PageDTO<>(
                page.getCurrent(),
                page.getSize(),
                page.getTotal(),
                page.getPages(),
                page.getRecords()
        );
    }
}
