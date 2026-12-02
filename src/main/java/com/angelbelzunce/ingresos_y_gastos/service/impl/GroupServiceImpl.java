package com.angelbelzunce.ingresos_y_gastos.service.impl;

import com.angelbelzunce.ingresos_y_gastos.dto.GroupMemberResponse;
import com.angelbelzunce.ingresos_y_gastos.dto.GroupRequest;
import com.angelbelzunce.ingresos_y_gastos.dto.GroupResponse;
import com.angelbelzunce.ingresos_y_gastos.entity.Group;
import com.angelbelzunce.ingresos_y_gastos.entity.GroupMember;
import com.angelbelzunce.ingresos_y_gastos.entity.User;
import com.angelbelzunce.ingresos_y_gastos.enums.UserRole;
import com.angelbelzunce.ingresos_y_gastos.exception.*;
import com.angelbelzunce.ingresos_y_gastos.mapper.GroupMapper;
import com.angelbelzunce.ingresos_y_gastos.mapper.GroupMemberMapper;
import com.angelbelzunce.ingresos_y_gastos.repository.GroupMemberRepository;
import com.angelbelzunce.ingresos_y_gastos.repository.GroupRepository;
import com.angelbelzunce.ingresos_y_gastos.repository.UserRepository;
import com.angelbelzunce.ingresos_y_gastos.service.GroupService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class GroupServiceImpl implements GroupService {

    private final GroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final UserRepository userRepository;
    private final GroupMapper groupMapper;
    private final GroupMemberMapper groupMemberMapper;

    @Override
    public GroupResponse findById(Long id, Long currentUserId) {
        Group group = groupRepository.findById(id)
                .orElseThrow(() -> new GroupNotFoundException(id));

        if (!groupMemberRepository.existsByGroupIdAndUserId(id, currentUserId)) {
            throw new UserNotInGroupException(currentUserId, id);
        }

        return groupMapper.toResponse(group);
    }

    @Override
    @Transactional(readOnly = true)
    public List<GroupMemberResponse> findMembers(Long groupId, Long currentUserId) {
        groupRepository.findById(groupId).orElseThrow(() -> new GroupNotFoundException(groupId));

        if (!groupMemberRepository.existsByGroupIdAndUserId(groupId, currentUserId)) {
            throw new UserNotInGroupException(currentUserId, groupId);
        }

        return groupMemberRepository.findByGroupId(groupId)
                .stream()
                .map(groupMemberMapper::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<GroupResponse> findGroupsByUserId(Long userId, Long currentUserId) {
        // A user's group list is private: only the user can read it
        if (!userId.equals(currentUserId)) {
            throw new OtherUserDataException(currentUserId, userId);
        }

        userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        return groupMemberRepository.findByUserId(userId)
                .stream()
                .map(groupMember -> groupMapper.toResponse(groupMember.getGroup()))
                .toList();

    }

    @Override
    @Transactional
    public GroupResponse create(GroupRequest request, Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        Group group = groupMapper.toEntity(request);
        group.setGroupOwner(user);
        Group savedGroup = groupRepository.save(group);

        GroupMember groupMember = new GroupMember();
        groupMember.setGroup(savedGroup);
        groupMember.setUser(user);
        groupMember.setUserRole(UserRole.ADMIN);

        groupMemberRepository.save(groupMember);

        return groupMapper.toResponse(savedGroup);
    }

    @Override
    public GroupResponse update(Long id, GroupRequest request, Long userId) {

        Group group = groupRepository.findById(id)
                .orElseThrow(() -> new GroupNotFoundException(id));

        userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        GroupMember groupMember = groupMemberRepository.findByGroupIdAndUserId(id, userId)
                .orElseThrow(() -> new UserNotInGroupException(userId, id));

        if (!groupMember.getUserRole().equals(UserRole.ADMIN)) {
            throw new UserIsNotAdminException(userId);
        }

        group.setName(request.name());
        Group saved = groupRepository.save(group);
        return groupMapper.toResponse(saved);
    }

    @Override
    public void delete(Long id, Long userId) {

        Group group = groupRepository.findById(id)
                .orElseThrow(() -> new GroupNotFoundException(id));

        userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        GroupMember groupMember = groupMemberRepository.findByGroupIdAndUserId(id, userId)
                .orElseThrow(() -> new UserNotInGroupException(userId, id));

        if (!groupMember.getUserRole().equals(UserRole.ADMIN)) {
            throw new UserIsNotAdminException(userId);
        }

        groupRepository.delete(group);
    }

    @Transactional
    @Override
    public void leave(Long groupId, Long currentUserId) {

        Group group = groupRepository.findById(groupId)
                .orElseThrow(() -> new GroupNotFoundException(groupId));

        GroupMember groupMember = groupMemberRepository.findByGroupIdAndUserId(groupId, currentUserId)
                .orElseThrow(() -> new UserNotInGroupException(currentUserId, groupId));

        List<GroupMember> memberList = groupMemberRepository.findByGroupId(groupId);

        if (memberList.size() == 1) {
            delete(groupId, currentUserId);
            return;
        }

        List<GroupMember> adminRoles = memberList
                .stream()
                .filter(member -> member.getUserRole().equals(UserRole.ADMIN))
                .toList();

        GroupMember newAdmin = null;

        if (adminRoles.size() == 1 && groupMember.getUserRole().equals(UserRole.ADMIN)) {

            newAdmin = memberList.stream()
                    .filter(members -> !members.getUser().getId().equals(currentUserId))
                    .min(Comparator.comparing(GroupMember::getJoinedAt))
                    .orElseThrow(RuntimeException::new); // TODO: Customize Exception

            newAdmin.setUserRole(UserRole.ADMIN);
        }

        if (group.getGroupOwner().getId().equals(currentUserId)) {

            GroupMember nextOwner;

            if (newAdmin != null){
                nextOwner = newAdmin;

            } else {

                nextOwner = adminRoles
                        .stream()
                        .filter(member -> !member.getUser().getId().equals(currentUserId))
                        .min(Comparator.comparing(GroupMember::getJoinedAt))
                        .orElseThrow(RuntimeException::new); // TODO: Customize Exception
            }

            group.setGroupOwner(nextOwner.getUser());

            groupRepository.save(group);
        }


        groupMemberRepository.delete(groupMember);
    }

    @Override
    public void addNewAdmin(Long groupId, Long newAdminId, Long currentUserId) {

        userRepository.findById(newAdminId)
                .orElseThrow(() -> new UserNotFoundException(newAdminId));

        userRepository.findById(currentUserId)
                .orElseThrow(() -> new UserNotFoundException(currentUserId));

        groupRepository.findById(groupId)
                .orElseThrow(() -> new GroupNotFoundException(groupId));

        GroupMember newAdminMember = groupMemberRepository.findByGroupIdAndUserId(groupId, newAdminId)
                .orElseThrow(() -> new UserNotInGroupException(newAdminId, groupId));

        if (newAdminMember.getUserRole().equals(UserRole.ADMIN)) {
            throw new UserIsAlreadyAdminException(newAdminId);
        }

        GroupMember currentAdmin = groupMemberRepository.findByGroupIdAndUserId(groupId, currentUserId)
                .orElseThrow(() -> new UserNotInGroupException(currentUserId, groupId));

        if (!currentAdmin.getUserRole().equals(UserRole.ADMIN)) {
            throw new UserIsNotAdminException(currentUserId);
        }

        newAdminMember.setUserRole(UserRole.ADMIN);

        groupMemberRepository.save(newAdminMember);

    }

    @Override
    public void quitAdmin(Long groupId, Long oldAdminId, Long currentUserId) {

        Group group = groupRepository.findById(groupId)
                .orElseThrow(() -> new GroupNotFoundException(groupId));

        userRepository.findById(currentUserId)
                .orElseThrow(() -> new UserNotFoundException(currentUserId));

        GroupMember currentAdmin = groupMemberRepository.findByGroupIdAndUserId(groupId, currentUserId)
                .orElseThrow(() -> new UserNotInGroupException(currentUserId, groupId));

        if (!currentAdmin.getUserRole().equals(UserRole.ADMIN)) {
            throw new UserIsNotAdminException(currentUserId);
        }

        userRepository.findById(oldAdminId)
                .orElseThrow(() -> new UserNotFoundException(oldAdminId));

        GroupMember oldAdminMember = groupMemberRepository.findByGroupIdAndUserId(groupId, oldAdminId)
                .orElseThrow(() -> new UserNotInGroupException(oldAdminId, groupId));

        if (group.getGroupOwner().getId().equals(oldAdminId)) {

            throw new IsCreatorOrAdminException(group.getGroupOwner().getId());
        }

        if (oldAdminMember.getUserRole().equals(UserRole.MEMBER)) {
            throw new MemberIsNotAdminException(oldAdminId);
        }

        oldAdminMember.setUserRole(UserRole.MEMBER);

        groupMemberRepository.save(oldAdminMember);

    }
}
