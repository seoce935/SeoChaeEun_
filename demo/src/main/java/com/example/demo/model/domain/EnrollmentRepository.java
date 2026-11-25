package com.example.demo.model.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

public @Repository // [11주차] 단계4 : 신청내역리포지토리
public interface EnrollmentRepository extends JpaRepository <Enrollment, Long> {
// 이미신청했는지: SELECT ... WHERE member_id = ? AND post_id = ?
boolean existsByMemberAndPost(Member member, Post post);
// 내신청내역(최근신청이위로) : member → username 으로찾기
List <Enrollment> findByMember_UsernameOrderByIdDesc(String username);
} 