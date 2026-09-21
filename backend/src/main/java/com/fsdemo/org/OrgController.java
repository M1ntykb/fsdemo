package com.fsdemo.org;

import com.fsdemo.auth.AuthService;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ApiResult;
import com.fsdemo.system.SysDept;
import com.fsdemo.system.SysDeptMapper;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/orgs")
@RequiredArgsConstructor
public class OrgController {

    private final SysDeptMapper deptMapper;
    private final AuthService authService;

    @GetMapping("/tree")
    public ApiResult<List<OrgNode>> tree() {
        LoginUser user = authService.requireUser();
        List<SysDept> all = deptMapper.selectList(null);
        all.sort(Comparator.comparing(d -> d.getOrderNum() == null ? 0 : d.getOrderNum()));
        List<SysDept> visible = all;
        if (!user.isFullAccess()) {
            visible = all.stream()
                    .filter(o -> visibleToCashier(o, user.getOrgId(), all))
                    .toList();
        }
        Map<Long, List<SysDept>> byParent = visible.stream().collect(Collectors.groupingBy(SysDept::getParentId));
        return ApiResult.ok(build(0L, byParent));
    }

    private boolean visibleToCashier(SysDept org, Long cashierOrgId, List<SysDept> all) {
        if (org.getDeptId().equals(cashierOrgId)) {
            return true;
        }
        Long p = org.getDeptId();
        SysDept current = all.stream().filter(o -> o.getDeptId().equals(cashierOrgId)).findFirst().orElse(null);
        while (current != null) {
            if (current.getDeptId().equals(p)) {
                return true;
            }
            Long pid = current.getParentId();
            current = all.stream().filter(o -> o.getDeptId().equals(pid)).findFirst().orElse(null);
        }
        return false;
    }

    private List<OrgNode> build(Long parentId, Map<Long, List<SysDept>> byParent) {
        List<SysDept> children = byParent.getOrDefault(parentId, List.of());
        List<OrgNode> nodes = new ArrayList<>();
        for (SysDept org : children) {
            OrgNode node = new OrgNode();
            node.setId(org.getDeptId());
            node.setName(org.getDeptName());
            node.setNodeType(org.getDeptCategory());
            node.setRegion(org.getRegion());
            node.setBranch(org.getBranch());
            node.setFillable(org.getFillable() != null && org.getFillable() == 1);
            node.setChildren(build(org.getDeptId(), byParent));
            nodes.add(node);
        }
        return nodes;
    }

    @Data
    public static class OrgNode {
        private Long id;
        private String name;
        private String nodeType;
        private String region;
        private String branch;
        private boolean fillable;
        private List<OrgNode> children;
    }
}
