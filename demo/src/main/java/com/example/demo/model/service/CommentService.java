package com.example.demo.model.service;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.demo.model.domain.Comment;
import com.example.demo.model.domain.Member;
import com.example.demo.model.domain.Post;
import com.example.demo.model.repository.CommentRepository;
import com.example.demo.model.repository.MemberRepository;
import com.example.demo.model.repository.PostRepository;

@Service
@Transactional(readOnly = true)
public class CommentService {

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final MemberRepository memberRepository;

    public CommentService(
            CommentRepository commentRepository,
            PostRepository postRepository,
            MemberRepository memberRepository) {

        this.commentRepository = commentRepository;
        this.postRepository = postRepository;
        this.memberRepository = memberRepository;
    }

    // 게시글별 댓글 조회
    public List<Comment> findByPost(Long postId) {

        return commentRepository.findByPostIdOrderByIdAsc(postId);
    }

    // 댓글 작성
    @Transactional
    public Comment write(Long postId, String content, String username) {

        if (content == null || content.isBlank()) {
            throw new IllegalArgumentException("댓글 내용을 입력하세요.");
        }

        content = content.trim();

        if (content.length() > 500) {
            throw new IllegalArgumentException(
                    "댓글은 500자까지 입력할 수 있습니다."
            );
        }

        if (username == null || username.isBlank()) {
            throw new AccessDeniedException("로그인이 필요합니다.");
        }

        Post post = postRepository.findById(postId)
                .orElseThrow(() ->
                        new IllegalArgumentException("게시글이 존재하지 않습니다.")
                );

        Member author = memberRepository.findByUsername(username)
                .orElseThrow(() ->
                        new IllegalArgumentException("회원이 존재하지 않습니다.")
                );

        Comment comment = new Comment();

        comment.setContent(content);
        comment.setPost(post);
        comment.setAuthor(author);
        comment.setCreatedAt(LocalDateTime.now());

        return commentRepository.save(comment);
    }

    // 댓글 삭제
    @Transactional
    public void delete(Long commentId) {

        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() ->
                        new IllegalArgumentException("댓글이 존재하지 않습니다.")
                );

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {

            throw new AccessDeniedException("로그인이 필요합니다.");
        }

        boolean isAdmin = authentication.getAuthorities().stream()
                .anyMatch(authority ->
                        "ROLE_ADMIN".equals(authority.getAuthority())
                );

        boolean isWriter = comment.getAuthor() != null
                && comment.getAuthor().getUsername()
                        .equals(authentication.getName());

        if (!isAdmin && !isWriter) {
            throw new AccessDeniedException(
                    "본인이 작성한 댓글만 삭제할 수 있습니다."
            );
        }

        commentRepository.delete(comment);
    }
}
