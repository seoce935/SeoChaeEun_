package com.example.demo.model.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.demo.model.domain.Enrollment;
import com.example.demo.model.domain.Member;
import com.example.demo.model.domain.Post;
import com.example.demo.model.dto.Notification;
import com.example.demo.model.dto.SeatMessage;
import com.example.demo.model.repository.EnrollmentRepository;
import com.example.demo.model.repository.MemberRepository;
import com.example.demo.model.repository.PostRepository;

@Service
public class EnrollmentService {

    private final EnrollmentRepository enrollmentRepository;
    private final PostRepository postRepository;
    private final MemberRepository memberRepository;
    private final ApplicationEventPublisher eventPublisher;

    public EnrollmentService(
            EnrollmentRepository enrollmentRepository,
            PostRepository postRepository,
            MemberRepository memberRepository,
            ApplicationEventPublisher eventPublisher) {

        this.enrollmentRepository = enrollmentRepository;
        this.postRepository = postRepository;
        this.memberRepository = memberRepository;
        this.eventPublisher = eventPublisher;
    }

    // 내 신청 내역
    @Transactional(readOnly = true)
    public List<Enrollment> findMine(String username) {
        return enrollmentRepository
                .findByMember_UsernameOrderByIdDesc(username);
    }

    @Transactional
    public void cancel(String username, Long enrollmentId) {
        Enrollment enrollment = enrollmentRepository
                .findByIdAndMember_Username(enrollmentId, username)
                .orElseThrow(() -> new IllegalStateException("신청 내역을 찾을 수 없습니다."));
        Post post = postRepository.findByIdForUpdate(enrollment.getPost().getId())
                .orElseThrow(() -> new IllegalStateException("모집글을 찾을 수 없습니다."));
        enrollment = enrollmentRepository
                .findByIdAndMember_Username(enrollmentId, username)
                .orElseThrow(() -> new IllegalStateException("신청 내역을 찾을 수 없습니다."));
        enrollmentRepository.delete(enrollment);
        post.setAppliedCount(Math.max(0, post.getAppliedCount() - 1));
        eventPublisher.publishEvent(SeatMessage.from(post));
    }

    // 바구니 신청 확정
    @Transactional
    public int confirm(String username, Collection<Long> postIds) {

        if (postIds == null || postIds.isEmpty()) {
            throw new IllegalStateException("바구니가 비어 있습니다.");
        }

        // 중복 제거 후 ID 정렬: 잠금 순서를 통일
        List<Long> orderedIds = new ArrayList<>(postIds);
        orderedIds.sort(Long::compareTo);

        Member member = memberRepository.findByUsername(username)
                .orElseThrow(() ->
                        new IllegalStateException("회원이 존재하지 않습니다."));

        for (Long postId : orderedIds) {

            Post post = postRepository.findByIdForUpdate(postId)
                    .orElseThrow(() ->
                            new IllegalStateException(
                                    "삭제된 모집글이 바구니에 있습니다."
                            ));

            // 모집 중인 글인지 확인
            if (!post.isRecruit()) {
                throw new IllegalStateException(
                        "현재 모집 중인 글이 아닙니다: " + post.getTitle()
                );
            }

            // 중복 신청 확인
            if (enrollmentRepository.existsByMemberAndPost(member, post)) {
                throw new IllegalStateException(
                        "이미 신청한 모집글입니다: " + post.getTitle()
                );
            }

            // 정원 확인
            if (post.isFull()) {
                throw new IllegalStateException(
                        "정원이 마감되었습니다: " + post.getTitle()
                );
            }

            // 신청 내역 저장
            Enrollment enrollment = new Enrollment();
            enrollment.setMember(member);
            enrollment.setPost(post);
            enrollment.setCreatedAt(LocalDateTime.now());

            try {
                enrollmentRepository.saveAndFlush(enrollment);
            } catch (DataIntegrityViolationException e) {
                throw new IllegalStateException(
                        "이미 신청한 모집글입니다: " + post.getTitle()
                );
            }

            // 신청 인원 증가
            post.setAppliedCount(post.getAppliedCount() + 1);
            postRepository.save(post);

            // 실시간 남은 자리 알림 이벤트
            eventPublisher.publishEvent(SeatMessage.from(post));

            // 모집글 작성자에게 알림
            String writer = post.getAuthor().getUsername();

            if (!writer.equals(username)) {

                eventPublisher.publishEvent(
                        new Notification(
                                writer,
                                member.getName() + "님이 '" + post.getTitle()
                                        + "'에 신청했습니다. ("
                                        + post.getAppliedCount() + "/"
                                        + post.getCapacity() + ")",
                                post.getId()
                        )
                );
            }
        }

        return orderedIds.size();
    }
}
