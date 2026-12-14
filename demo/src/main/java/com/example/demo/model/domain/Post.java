package com.example.demo.model.domain;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;

@Entity // 게시글 엔티티: posts 테이블
@Table(name = "posts")
@Data // getter/setter/toString 등 필수 메서드 자동 생성
public class Post {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY) // 자동 증가 (1, 2, 3 ...)
    private Long id;

    @Column(nullable = false, length = 100) // 제목: 필수, 100자까지
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT") // 내용: 긴 글도 저장
    private String content;

    @ManyToOne(fetch = FetchType.LAZY) // 작성자: 회원 1명이 글 여러 개 (N:1)
    @JoinColumn(name = "member_id", nullable = false) // 외래 키(FK) 컬럼 이름
    private Member author;

    @Column(nullable = false) // 작성 시간
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt; // 수정 시간 (수정한 적 없으면 null)

    @Column(nullable = false) // 조회수 (연습문제에서 사용)
    private int viewCount = 0;

    // 글 1개 → 댓글 여러 개 (1:N). 글을 지우면 댓글도 함께 지운다
    @OneToMany(mappedBy = "post", cascade = CascadeType.REMOVE)
    // 외래 키는 Comment.post가 관리
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    private List<Comment> comments = new ArrayList<>();

    // [11주차] 단계1 : 모집글(정원이있으면모집글, null 이면일반글)

    @Column
    private Integer capacity; // 정원(모집인원)

    @Column(name = "applied_count", nullable = false) // 신청한인원(신청확정마다1 증가)
    private int appliedCount = 0;

    @Column(name = "poster_file", length = 255)
    private String posterFile; // 포스터이미지: uploads/ 에저장된파일이름(단계2)

    public boolean isRecruit() {
        return capacity != null;
    } // 모집글인가

    public boolean isFull() {
        return isRecruit() && appliedCount >= capacity;
    } // 마감인가

    public int getRemaining() {
        return isRecruit() ? capacity - appliedCount : 0;
    } // 남은자리
}