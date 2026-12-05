package com.skillgap.controller;

import com.skillgap.dto.RoleDtos;
import com.skillgap.service.RoleService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/roles")
public class RoleController {

    private final RoleService roleService;

    public RoleController(RoleService roleService) {
        this.roleService = roleService;
    }

    @GetMapping
    public ResponseEntity<List<RoleDtos.JobRoleDto>> listRoles() {
        return ResponseEntity.ok(roleService.listRoles());
    }

    @GetMapping("/{roleId}/skills")
    public ResponseEntity<RoleDtos.RoleSkillMapDto> getRoleSkillMap(@PathVariable Long roleId) {
        return ResponseEntity.ok(roleService.getRoleSkillMap(roleId));
    }
}
