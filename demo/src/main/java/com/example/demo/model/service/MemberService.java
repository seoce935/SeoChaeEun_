package com.example.demo.model.service;

import java.util.List;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.example.demo.model.domain.Member;
import com.example.demo.model.dto.MemberForm;
import com.example.demo.model.repository.CommentRepository;
import com.example.demo.model.repository.MemberRepository;
import com.example.demo.model.repository.PostRepository;

@Service
public class MemberService implements UserDetailsService {

    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final PostRepository postRepository;
    private final CommentRepository commentRepository;

    public MemberService(
            MemberRepository memberRepository,
            PasswordEncoder passwordEncoder,
            PostRepository postRepository,
            CommentRepository commentRepository) {

        this.memberRepository = memberRepository;
        this.passwordEncoder = passwordEncoder;
        this.postRepository = postRepository;
        this.commentRepository = commentRepository;
    }

    // 회원가입
    @Transactional
    public Member signup(MemberForm form) {

        if (form == null
                || form.getUsername() == null
                || form.getUsername().isBlank()
                || form.getPassword() == null
                || form.getPassword().isBlank()
                || form.getName() == null
                || form.getName().isBlank()) {
            throw new IllegalArgumentException("회원 정보를 입력해주세요.");
        }

        if (!form.getPassword().equals(form.getPasswordConfirm())) {
            throw new IllegalArgumentException("비밀번호가 일치하지 않습니다.");
        }

        if (memberRepository.existsByUsername(form.getUsername())) {
            throw new IllegalArgumentException("이미 사용 중인 아이디입니다.");
        }

        Member member = new Member();
        member.setUsername(form.getUsername().trim());
        member.setPassword(passwordEncoder.encode(form.getPassword()));
        member.setName(form.getName().trim());
        member.setRole("USER");

        return memberRepository.save(member);
    }

    // 로그인 시 회원 정보 조회
    @Override
    public UserDetails loadUserByUsername(String username)
            throws UsernameNotFoundException {

        Member member = memberRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException(
                        "회원을 찾을 수 없습니다: " + username));

        return User.builder()
                .username(member.getUsername())
                .password(member.getPassword())
                .roles(member.getRole())
                .build();
    }

    // 아이디로 회원 조회
    @Transactional(readOnly = true)
    public Member findByUsername(String username) {
        return memberRepository.findByUsername(username)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "회원이 존재하지 않습니다."));
    }

    // 전체 회원 조회
    @Transactional(readOnly = true)
    public List<Member> findAll() {
        return memberRepository.findAll(Sort.by("id"));
    }

    // 관리자 권한으로 회원 권한 변경
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public Member changeRole(Long id, String role) {
        Member member = memberRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "회원이 존재하지 않습니다: " + id));

        checkNotMe(member);

        if (!"USER".equals(role)
                && !"MANAGER".equals(role)
                && !"ADMIN".equals(role)) {
            throw new IllegalArgumentException("올바르지 않은 권한입니다.");
        }

        member.setRole(role);

        return memberRepository.save(member);
    }

    // 관리자 권한으로 회원 삭제
    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public void deleteMember(Long id) {

        Member member = memberRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException(
                        "회원이 존재하지 않습니다."));

        checkNotMe(member);

        if (postRepository.existsByAuthor(member)
                || commentRepository.existsByAuthor(member)) {
            throw new IllegalArgumentException(
                    "작성한 글이나 댓글이 있는 회원은 삭제할 수 없습니다.");
        }

        memberRepository.delete(member);
    }

    // 현재 로그인한 관리자 본인의 권한 변경·삭제 방지
    private void checkNotMe(Member member) {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication != null
                && authentication.isAuthenticated()
                && authentication.getName().equals(member.getUsername())) {

            throw new IllegalArgumentException(
                    "자기 자신의 권한 변경·삭제는 할 수 없습니다.");
        }
    }
}
