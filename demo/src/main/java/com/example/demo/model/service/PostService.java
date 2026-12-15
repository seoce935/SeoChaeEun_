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
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import com.example.demo.model.domain.Member;
import com.example.demo.model.domain.Post;
import com.example.demo.model.dto.PostForm;
import com.example.demo.model.repository.MemberRepository;
import com.example.demo.model.repository.EnrollmentRepository;
import com.example.demo.model.repository.PostRepository;
import org.springframework.dao.DataAccessException;

@Service
@Transactional(readOnly = true)
public class PostService {

    private final PostRepository postRepository;
    private final MemberRepository memberRepository;
    private final FileStore fileStore;
    private final EnrollmentRepository enrollmentRepository;

    public static final int PAGE_SIZE = 10;

    public PostService(
            PostRepository postRepository,
            MemberRepository memberRepository,
            FileStore fileStore,
            EnrollmentRepository enrollmentRepository) {

        this.postRepository = postRepository;
        this.memberRepository = memberRepository;
        this.fileStore = fileStore;
        this.enrollmentRepository = enrollmentRepository;
    }

    // 게시글 페이징 조회
    public Page<Post> findPage(int page) {

        PageRequest pageable = PageRequest.of(
                Math.max(page, 0),
                PAGE_SIZE,
                Sort.by(Sort.Direction.DESC, "id")
        );

        return postRepository.findAll(pageable);
    }

    // 게시글 검색 및 페이징
    public Page<Post> findPage(String keyword, int page) {

        PageRequest pageable = PageRequest.of(
                Math.max(page, 0),
                PAGE_SIZE,
                Sort.by(Sort.Direction.DESC, "id")
        );

        if (keyword == null || keyword.isBlank()) {
            return postRepository.findAll(pageable);
        }

        return postRepository.search(
                keyword.trim(),
                pageable
        );
    }

    public Page<Post> findMyPage(String username, int page) {
        PageRequest pageable = PageRequest.of(
                Math.max(page, 0),
                PAGE_SIZE
        );
        return postRepository.findByAuthor_UsernameOrderByCreatedAtDesc(
                username,
                pageable
        );
    }

    // 바구니에 담긴 게시글 조회
    public List<Post> findAllById(Collection<Long> ids) {

        if (ids == null || ids.isEmpty()) {
            return List.of();
        }

        return postRepository.findAllById(ids);
    }

    // 게시글 상세 조회
    public Post findById(Long id) {

        if (id == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "글이 존재하지 않습니다."
            );
        }

        return postRepository.findById(id)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "글이 존재하지 않습니다."
                        )
                );
    }

    @Transactional
    public Post read(Long id) {
        Post post = findById(id);
        post.setViewCount(post.getViewCount() + 1);
        return post;
    }

    // 전체 게시글 조회
    public List<Post> findAll() {

        return postRepository.findAll(
                Sort.by(Sort.Direction.DESC, "id")
        );
    }

    // 게시글 작성
    @Transactional
    public Post write(PostForm form, String username) {

        validate(form);
        checkLogin(username);

        Member author = memberRepository.findByUsername(username)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "회원이 존재하지 않습니다."
                        )
                );

        Post post = new Post();

        post.setTitle(form.getTitle().trim());
        post.setContent(form.getContent().trim());
        post.setAuthor(author);
        post.setCreatedAt(LocalDateTime.now());
        post.setCapacity(form.getCapacity());
        String posterFile = fileStore.save(form.getPoster());
        post.setPosterFile(posterFile);
        try {
            return postRepository.saveAndFlush(post);
        } catch (DataAccessException e) {
            fileStore.delete(posterFile);
            throw e;
        }
    }

    // 게시글 수정 화면 조회
    public Post findForEdit(Long id) {

        Post post = findById(id);

        checkWriter(post);

        return post;
    }

    // 게시글 수정
    @Transactional
    public Post edit(Long id, PostForm form) {

        validate(form);

        Post post = findById(id);

        checkWriter(post);

        post.setTitle(form.getTitle().trim());
        post.setContent(form.getContent().trim());
        post.setUpdatedAt(LocalDateTime.now());

        if (form.getPoster() != null && !form.getPoster().isEmpty()) {
            String oldPoster = post.getPosterFile();
            String newPoster = fileStore.save(form.getPoster());
            post.setPosterFile(newPoster);
            try {
                Post saved = postRepository.saveAndFlush(post);
                deleteAfterCommit(oldPoster);
                return saved;
            } catch (DataAccessException e) {
                fileStore.delete(newPoster);
                throw e;
            }
        }

        return postRepository.save(post);
    }

    // 게시글 삭제
    @Transactional
    public void delete(Long id) {

        Post post = findById(id);

        if (!isAdmin()) {
            checkWriter(post);
        }

        if (enrollmentRepository.existsByPost(post)) {
            throw new IllegalStateException("신청자가 있는 모집글은 삭제할 수 없습니다.");
        }

        postRepository.delete(post);
        deleteAfterCommit(post.getPosterFile());
    }

    private void deleteAfterCommit(String filename) {
        if (filename == null) return;
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            fileStore.delete(filename);
                        }
                    });
        } else {
            fileStore.delete(filename);
        }
    }

    // 로그인 확인
    private void checkLogin(String username) {

        if (username == null || username.isBlank()) {
            throw new AccessDeniedException(
                    "로그인이 필요합니다."
            );
        }
    }

    // 작성자 권한 확인
    private void checkWriter(Post post) {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {

            throw new AccessDeniedException(
                    "로그인이 필요합니다."
            );
        }

        String loginUsername = authentication.getName();

        if (!isAdmin() && (post.getAuthor() == null
                || !post.getAuthor().getUsername().equals(loginUsername))) {

            throw new AccessDeniedException(
                    "본인이 작성한 게시글만 수정·삭제할 수 있습니다."
            );
        }
    }

    // 관리자 확인
    private boolean isAdmin() {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {

            return false;
        }

        return authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        "ROLE_ADMIN".equals(authority.getAuthority())
                );
    }

    // 입력값 검증
    private void validate(PostForm form) {

        if (form == null) {
            throw new IllegalArgumentException(
                    "입력 내용을 확인하세요."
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

        if (form.getCapacity() != null
                && (form.getCapacity() < 1
                || form.getCapacity() > 100)) {

            throw new IllegalArgumentException(
                    "모집 인원은 1~100명으로 입력하세요."
            );
        }
    }
}
