package com.example.app.user;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;

/** SQL lives in resources/mapper/RolePermissionMapper.xml. */
@Mapper
interface RolePermissionMapper {

  List<RoleRow> findRoles();

  List<Grant> findAll();

  record RoleRow(Role name, String description) {}

  record Grant(Role role, Permission permission) {}
}
