package com.fsdemo.system;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fsdemo.auth.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SysDeptService {

    private final SysDeptMapper deptMapper;
    private final SysUserMapper userMapper;
    private final AuthService authService;

    public List<SysDept> list(String deptName, String status) {
        authService.requireFullAccess();
        LambdaQueryWrapper<SysDept> q = new LambdaQueryWrapper<SysDept>().orderByAsc(SysDept::getOrderNum);
        if (deptName != null && !deptName.isBlank()) {
            q.like(SysDept::getDeptName, deptName.trim());
        }
        if (status != null && !status.isBlank()) {
            q.eq(SysDept::getStatus, status);
        }
        return deptMapper.selectList(q);
    }

    public List<SysDept> tree() {
        List<SysDept> all = list(null, null);
        Map<Long, List<SysDept>> byParent = all.stream().collect(Collectors.groupingBy(SysDept::getParentId));
        return build(0L, byParent);
    }

    public SysDept get(Long deptId) {
        authService.requireFullAccess();
        SysDept dept = deptMapper.selectById(deptId);
        if (dept == null) {
            throw new IllegalArgumentException("部门不存在");
        }
        return dept;
    }

    @Transactional
    public void add(SysDept incoming) {
        authService.requireFullAccess();
        validateName(incoming, null);
        incoming.setDeptId(nextId());
        incoming.setStatus(incoming.getStatus() == null ? "0" : incoming.getStatus());
        incoming.setParentId(incoming.getParentId() == null ? 0L : incoming.getParentId());
        incoming.setAncestors(ancestorsOf(incoming.getParentId()));
        incoming.setFillable(incoming.getFillable() == null ? 0 : incoming.getFillable());
        incoming.setRegion(blankToNone(incoming.getRegion()));
        incoming.setBranch(blankToNone(incoming.getBranch()));
        if (incoming.getOrderNum() == null) {
            incoming.setOrderNum(0);
        }
        deptMapper.insert(incoming);
    }

    @Transactional
    public void edit(SysDept incoming) {
        authService.requireFullAccess();
        SysDept current = get(incoming.getDeptId());
        if (incoming.getParentId() != null && incoming.getParentId().equals(incoming.getDeptId())) {
            throw new IllegalArgumentException("上级部门不能是自己");
        }
        validateName(incoming, incoming.getDeptId());
        current.setDeptName(incoming.getDeptName());
        current.setDeptCategory(incoming.getDeptCategory());
        current.setOrderNum(incoming.getOrderNum());
        current.setPhone(incoming.getPhone());
        current.setEmail(incoming.getEmail());
        current.setStatus(incoming.getStatus());
        current.setRegion(blankToNone(incoming.getRegion()));
        current.setBranch(blankToNone(incoming.getBranch()));
        current.setFillable(incoming.getFillable() == null ? 0 : incoming.getFillable());
        if (incoming.getParentId() != null) {
            current.setParentId(incoming.getParentId());
            current.setAncestors(ancestorsOf(incoming.getParentId()));
        }
        deptMapper.updateById(current);
    }

    @Transactional
    public void remove(Long deptId) {
        authService.requireFullAccess();
        if (deptId == 1L || deptId == 2L) {
            throw new IllegalArgumentException("默认组织不允许删除");
        }
        Long children = deptMapper.selectCount(new LambdaQueryWrapper<SysDept>().eq(SysDept::getParentId, deptId));
        if (children != null && children > 0) {
            throw new IllegalArgumentException("存在下级组织，不允许删除");
        }
        Long users = userMapper.selectCount(new LambdaQueryWrapper<SysUser>().eq(SysUser::getDeptId, deptId));
        if (users != null && users > 0) {
            throw new IllegalArgumentException("组织存在用户，不允许删除");
        }
        deptMapper.deleteById(deptId);
    }

    private void validateName(SysDept incoming, Long excludeId) {
        if (incoming.getDeptName() == null || incoming.getDeptName().isBlank()) {
            throw new IllegalArgumentException("部门名称不能为空");
        }
        Long parentId = incoming.getParentId() == null ? 0L : incoming.getParentId();
        LambdaQueryWrapper<SysDept> q = new LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getDeptName, incoming.getDeptName().trim())
                .eq(SysDept::getParentId, parentId);
        if (excludeId != null) {
            q.ne(SysDept::getDeptId, excludeId);
        }
        if (deptMapper.selectCount(q) > 0) {
            throw new IllegalArgumentException("同一上级下部门名称已存在");
        }
    }

    private String ancestorsOf(Long parentId) {
        if (parentId == null || parentId == 0L) {
            return "0";
        }
        SysDept parent = deptMapper.selectById(parentId);
        if (parent == null) {
            throw new IllegalArgumentException("上级部门不存在");
        }
        return parent.getAncestors() + "," + parent.getDeptId();
    }

    private long nextId() {
        List<SysDept> all = deptMapper.selectList(null);
        return all.stream().mapToLong(SysDept::getDeptId).max().orElse(0L) + 1;
    }

    private static String blankToNone(String value) {
        return value == null || value.isBlank() ? "NONE" : value;
    }

    private List<SysDept> build(Long parentId, Map<Long, List<SysDept>> byParent) {
        List<SysDept> children = new ArrayList<>(byParent.getOrDefault(parentId, List.of()));
        children.sort(Comparator.comparing(d -> d.getOrderNum() == null ? 0 : d.getOrderNum()));
        for (SysDept dept : children) {
            dept.setChildren(build(dept.getDeptId(), byParent));
        }
        return children;
    }
}
