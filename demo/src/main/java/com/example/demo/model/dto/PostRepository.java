package com.example.demo.model.dto;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;

import com.example.demo.model.domain.Member;
import com.example.demo.model.domain.Post;

public interface PostRepository extends JpaRepository<Post, Long> {
	@Query("SELECT p FROM Post p WHERE p.title LIKE %:keyword% OR p.content LIKE %:keyword%")
	Page<Post> search(@Param("keyword") String keyword, Pageable pageable);

	boolean existsByAuthor(Member author); // 이 회원이 쓴 글이 있는지
}