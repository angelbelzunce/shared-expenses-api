package com.angelbelzunce.ingresos_y_gastos.service.impl;

import com.angelbelzunce.ingresos_y_gastos.dto.UserRequest;
import com.angelbelzunce.ingresos_y_gastos.dto.UserResponse;
import com.angelbelzunce.ingresos_y_gastos.entity.GroupMember;
import com.angelbelzunce.ingresos_y_gastos.entity.User;
import com.angelbelzunce.ingresos_y_gastos.exception.EmailAlreadyExistsException;
import com.angelbelzunce.ingresos_y_gastos.exception.UserNotFoundException;
import com.angelbelzunce.ingresos_y_gastos.mapper.UserMapper;
import com.angelbelzunce.ingresos_y_gastos.repository.GroupMemberRepository;
import com.angelbelzunce.ingresos_y_gastos.repository.UserRepository;
import com.angelbelzunce.ingresos_y_gastos.service.GroupService;
import com.angelbelzunce.ingresos_y_gastos.service.RefreshTokenService;
import com.angelbelzunce.ingresos_y_gastos.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final GroupMemberRepository memberRepository;
    private final GroupService groupService;
    private final RefreshTokenService refreshTokenService;

    @Override
    public UserResponse findById(Long id, Long currentUserId) {
        UserResponse response = userMapper.toResponse(userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException(id)));

        // The email is private: other users only see the id and the name
        if (!id.equals(currentUserId)) {
            return new UserResponse(response.id(), response.name(), null);
        }

        return response;
    }

    @Override
    public UserResponse create(UserRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new EmailAlreadyExistsException(request.email());
        }

        User user = userMapper.toEntity(request);
        user.setPassword(passwordEncoder.encode(user.getPassword()));
        User savedUser = userRepository.save(user);

        return userMapper.toResponse(savedUser);

    }

    @Transactional
    @Override
    public void delete(Long userId) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException(userId));

        List<GroupMember> groupMembers = memberRepository.findByUserId(userId);

        for (GroupMember member : groupMembers) {
            Long groupId = member.getGroup().getId();

            groupService.leave(groupId, userId);

        }

        refreshTokenService.deleteAllByUser(userId);

        user.setName("Unknown User");
        user.setEmail("deleted-" + userId + "@deleted.invalid");
        user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));

        userRepository.save(user);
    }
}
