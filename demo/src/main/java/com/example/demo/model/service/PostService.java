package com.example.demo.model.service;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.demo.model.domain.Member;
import com.example.demo.model.domain.Post;
import com.example.demo.model.dto.PostForm;
import com.example.demo.model.repository.MemberRepository;
import com.example.demo.model.repository.PostRepository;

@Service
@Transactional(readOnly = true)
public class PostService {

    private final PostRepository postRepository;
    private final MemberRepository memberRepository;

    public PostService(
            PostRepository postRepository,
            MemberRepository memberRepository
    ) {
        this.postRepository = postRepository;
        this.memberRepository = memberRepository;
    }

    public static final int PAGE_SIZE = 10; // 한 페이지에 보여줄 글 수

    // [10주차] 단계 1: 페이지 목록 (page는 0부터)
    public Page<Post> findPage(int page) { // 반환 타입은 Page
        PageRequest pageable = PageRequest.of(
                Math.max(page, 0),
                PAGE_SIZE,
                Sort.by(Sort.Direction.DESC, "id")
        );

        return postRepository.findAll(pageable);
        // SELECT ... ORDER BY id DESC LIMIT 10 OFFSET page*10
    }

    // [10주차] 단계 2: 페이지 목록 + 검색 (검색어가 없으면 전체)
    public Page<Post> findPage(String keyword, int page) {
        PageRequest pageable = PageRequest.of(
                Math.max(page, 0),
                PAGE_SIZE,
                Sort.by(Sort.Direction.DESC, "id")
        );

        if (keyword == null || keyword.isBlank()) {
            // 앞이 true면 뒤를 실행하지 않음
            return postRepository.findAll(pageable);
        }

        return postRepository.search(keyword.trim(), pageable);
        // 검색 결과도 10개씩
    }

    // [11주차] 단계 3 : 바구니에 담긴 글들 (번호 목록으로 한 번에)
    public List<Post> findAllById(Collection<Long> ids) {
        return postRepository.findAllById(ids);
        // SELECT ... WHERE id IN (?, ?, ?)
    }

    public Post findById(Long id) {
        if (id == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "글이 존재하지 않습니다."
            );
        }

        return postRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "글이 존재하지 않습니다."
                ));
    }

    public List<Post> findAll() {
        return postRepository.findAll(
                Sort.by(Sort.Direction.DESC, "id")
        );
    }

    @Transactional
    public Post write(PostForm form, String username) {
        validate(form);

        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("로그인이 필요합니다.");
        }

        Member author = memberRepository.findByUsername(username)
                .orElseThrow(() ->
                        new IllegalArgumentException("회원이 존재하지 않습니다."));

        Post post = new Post();
        post.setTitle(form.getTitle().trim());
        post.setContent(form.getContent().trim());
        post.setAuthor(author);
        post.setCreatedAt(LocalDateTime.now());
        post.setCapacity(form.getCapacity()); // [11주차] 단계 1 : 정원 (비우면 null = 일반 글)

        return postRepository.save(post);
    }

    public Post findForEdit(Long id) {
        Post post = findById(id);
        checkWriter(post);
        return post;
    }

    @Transactional
    public Post edit(Long id, PostForm form) {
        validate(form);

        Post post = findForEdit(id);
        post.setTitle(form.getTitle().trim());
        post.setContent(form.getContent().trim());
        post.setUpdatedAt(LocalDateTime.now());

        return postRepository.save(post);
    }

    @Transactional
    public void delete(Long id) {
        Post post = findById(id);

        if (!isAdmin()) {
            checkWriter(post);
        }

        postRepository.delete(post);
    }

    private void checkWriter(Post post) {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();
        String loginUsername = authentication.getName();

        if (post.getAuthor() == null
                || !post.getAuthor().getUsername().equals(loginUsername)) {
            throw new AccessDeniedException(
                    "본인이 쓴 글만 수정·삭제할 수 있습니다."
            );
        }
    }

    private boolean isAdmin() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        return authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN"));
    }

    private void validate(PostForm form) {
        if (form == null) {
            throw new IllegalArgumentException("입력 내용을 확인하세요.");
        }

        // [11주차] 단계 1 : 모집 인원은 1~100명
        if (form.getCapacity() != null
                && (form.getCapacity() < 1 || form.getCapacity() > 100)) {
            throw new IllegalArgumentException(
                    "모집 인원은 1~100명으로 입력하세요."
            );
        }

        String title = form.getTitle();
        String content = form.getContent();

        if (title == null || title.isBlank()
                || content == null || content.isBlank()) {
            throw new IllegalArgumentException(
                    "제목과 내용을 모두 입력하세요."
            );
        }

        if (title.trim().length() > 100) {
            throw new IllegalArgumentException(
                    "제목은 100자까지 입력할 수 있습니다."
            );
        }
    }
}