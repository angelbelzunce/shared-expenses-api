package com.angelbelzunce.ingresos_y_gastos.service;

import com.angelbelzunce.ingresos_y_gastos.dto.GroupMemberResponse;
import com.angelbelzunce.ingresos_y_gastos.dto.GroupRequest;
import com.angelbelzunce.ingresos_y_gastos.dto.GroupResponse;

import java.util.List;

public interface GroupService {

    GroupResponse findById(Long id, Long currentUserId);
    List<GroupMemberResponse> findMembers(Long groupId, Long currentUserId);
    List<GroupResponse> findGroupsByUserId(Long userId, Long currentUserId);
    GroupResponse create(GroupRequest request, Long userId);
    GroupResponse update(Long id, GroupRequest request, Long userId);
    void delete(Long id, Long userId);
    void leave(Long groupId, Long currentUserId);
    void addNewAdmin(Long groupId, Long newAdminId, Long currentUserId);
    void quitAdmin(Long groupId, Long oldAdminId, Long currentUserId);
}
