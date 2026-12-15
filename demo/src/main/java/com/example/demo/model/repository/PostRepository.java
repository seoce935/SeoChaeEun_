package com.example.demo.model.repository;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.demo.model.domain.Member;
import com.example.demo.model.domain.Post;

import jakarta.persistence.LockModeType;

public interface PostRepository extends JpaRepository<Post, Long> {

    Page<Post> findByAuthor_UsernameOrderByCreatedAtDesc(
            String username,
            Pageable pageable
    );

    // 9주차: 작성자가 작성한 게시글이 있는지 확인
    boolean existsByAuthor(Member author);

    // 10주차: 제목 또는 내용으로 게시글 검색
    @Query("SELECT p FROM Post p WHERE p.title LIKE %:keyword% OR p.content LIKE %:keyword%")
    Page<Post> search(@Param("keyword") String keyword, Pageable pageable);

    // 13주차: 신청 동시성 제어를 위한 비관적 잠금
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Post p WHERE p.id = :id")
    Optional<Post> findByIdForUpdate(@Param("id") Long id);
}
