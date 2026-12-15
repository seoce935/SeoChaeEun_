package com.example.demo.model.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.example.demo.model.domain.Enrollment;
import com.example.demo.model.domain.Member;
import com.example.demo.model.domain.Post;

@Repository
public interface EnrollmentRepository
        extends JpaRepository<Enrollment, Long> {

    // 이미 신청했는지 확인
    boolean existsByMemberAndPost(Member member, Post post);

    // 회원의 신청 내역 조회
    List<Enrollment> findByMember_UsernameOrderByIdDesc(
            String username
    );

    java.util.Optional<Enrollment> findByIdAndMember_Username(
            Long id, String username);

    long countByPost(Post post);

    boolean existsByPost(Post post);
}
