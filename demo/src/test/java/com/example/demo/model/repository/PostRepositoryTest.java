package com.example.demo.model.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;

import com.example.demo.model.domain.Member;
import com.example.demo.model.domain.Post;

@DataJpaTest
class PostRepositoryTest {

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private MemberRepository memberRepository;

    @Test
    void findsOnlyUsersPostsInNewestFirstOrder() {
        Member userA = memberRepository.save(member("user-a"));
        Member userB = memberRepository.save(member("user-b"));

        LocalDateTime now = LocalDateTime.now();
        postRepository.save(post(userA, "A older", now.minusDays(2)));
        postRepository.save(post(userB, "B latest", now));
        postRepository.save(post(userA, "A latest", now.minusDays(1)));

        Page<Post> result = postRepository
                .findByAuthor_UsernameOrderByCreatedAtDesc(
                        "user-a",
                        PageRequest.of(0, 10)
                );

        assertThat(result.getTotalElements()).isEqualTo(2);
        assertThat(result.getContent())
                .extracting(Post::getTitle)
                .containsExactly("A latest", "A older");
        assertThat(result.getContent())
                .allSatisfy(post -> assertThat(post.getAuthor().getUsername())
                        .isEqualTo("user-a"));
    }

    private Member member(String username) {
        Member member = new Member();
        member.setUsername(username);
        member.setPassword("encoded-password");
        member.setName(username);
        member.setRole("USER");
        return member;
    }

    private Post post(Member author, String title, LocalDateTime createdAt) {
        Post post = new Post();
        post.setTitle(title);
        post.setContent(title + " content");
        post.setAuthor(author);
        post.setCreatedAt(createdAt);
        return post;
    }
}
