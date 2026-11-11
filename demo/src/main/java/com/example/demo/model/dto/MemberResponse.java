package com.example.demo.model.dto;

import com.example.demo.model.domain.Member;

public record MemberResponse(
        Long id,
        String username,
        String name,
        String role
) {
    public static MemberResponse from(Member member) {
        if (member == null) {
            throw new IllegalArgumentException("회원 정보가 없습니다.");
        }

        return new MemberResponse(
                member.getId(),
                member.getUsername(),
                member.getName(),
                member.getRole()
        );
    }
}