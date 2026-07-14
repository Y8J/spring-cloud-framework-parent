package com.framework.user.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.framework.user.entity.SysMenu;
import com.framework.user.mapper.SysMenuMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 系统菜单服务。
 *
 * @author framework
 */
@Slf4j
@Service
public class SysMenuService extends ServiceImpl<SysMenuMapper, SysMenu> {

    /**
     * 查询菜单树（按 parentId 构建树形结构）。
     */
    public List<SysMenu> getMenuTree() {
        LambdaQueryWrapper<SysMenu> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(SysMenu::getSort);
        List<SysMenu> allMenus = this.list(wrapper);

        Map<Long, List<SysMenu>> childrenMap = allMenus.stream()
                .filter(m -> m.getParentId() != null && m.getParentId() != 0)
                .collect(Collectors.groupingBy(SysMenu::getParentId));

        List<SysMenu> tree = new ArrayList<>();
        for (SysMenu menu : allMenus) {
            if (menu.getParentId() == null || menu.getParentId() == 0) {
                menu.setChildren(childrenMap.getOrDefault(menu.getId(), new ArrayList<>()));
                tree.add(menu);
            }
        }
        return tree;
    }

    /**
     * 查询用户拥有的菜单树。
     */
    public List<SysMenu> getMenuTreeByUserId(Long userId) {
        List<SysMenu> userMenus = this.baseMapper.selectMenusByUserId(userId);

        Map<Long, List<SysMenu>> childrenMap = userMenus.stream()
                .filter(m -> m.getParentId() != null && m.getParentId() != 0)
                .collect(Collectors.groupingBy(SysMenu::getParentId));

        List<SysMenu> tree = new ArrayList<>();
        for (SysMenu menu : userMenus) {
            if (menu.getParentId() == null || menu.getParentId() == 0) {
                menu.setChildren(childrenMap.getOrDefault(menu.getId(), new ArrayList<>()));
                tree.add(menu);
            }
        }
        return tree;
    }

    /**
     * 查询角色拥有的菜单 ID 列表。
     */
    public List<Long> getMenuIdsByRoleId(Long roleId) {
        return this.baseMapper.selectMenuIdsByRoleId(roleId);
    }
}
