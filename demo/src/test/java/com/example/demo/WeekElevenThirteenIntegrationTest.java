package com.example.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.example.demo.model.domain.Member;
import com.example.demo.model.domain.Post;
import com.example.demo.config.WebSocketConfig;
import com.example.demo.model.repository.EnrollmentRepository;
import com.example.demo.model.repository.MemberRepository;
import com.example.demo.model.repository.PostRepository;
import com.example.demo.model.service.EnrollmentService;
import com.example.demo.model.service.PostService;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:week-eleven-thirteen;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=30000",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.upload-dir=target/week-eleven-thirteen-uploads",
        "REMEMBER_ME_KEY=isolated-week-eleven-thirteen-test-key"
})
@AutoConfigureMockMvc
class WeekElevenThirteenIntegrationTest {

    private static final Pattern CSRF_PATTERN = Pattern.compile(
            "name=\"_csrf\" value=\"([^\"]+)\"");

    @Autowired private MockMvc mockMvc;
    @Autowired private MemberRepository memberRepository;
    @Autowired private PostRepository postRepository;
    @Autowired private EnrollmentRepository enrollmentRepository;
    @Autowired private EnrollmentService enrollmentService;
    @Autowired private PostService postService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Value("${app.upload-dir}") private String uploadDir;

    @MockitoBean private SimpMessagingTemplate messagingTemplate;

    @Test
    void posterUploadIsStoredAndServedThroughUploadsRoute() throws Exception {
        Member author = saveMember("upload-author");
        MockHttpSession session = session(author);
        String csrf = csrfToken("/board/write", session);
        byte[] pngHeader = new byte[] {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};
        MockMultipartFile poster = new MockMultipartFile(
                "poster", "poster.png", "image/png", pngHeader);

        MvcResult response = mockMvc.perform(multipart("/board/write")
                        .file(poster)
                        .session(session)
                        .param("_csrf", csrf)
                        .param("title", "업로드 테스트")
                        .param("content", "포스터 저장 확인")
                        .param("capacity", "4"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        String location = response.getResponse().getRedirectedUrl();
        Long postId = Long.valueOf(location.substring(location.lastIndexOf('/') + 1));
        Post saved = postRepository.findById(postId).orElseThrow();
        assertTrue(saved.getPosterFile().endsWith(".png"));
        assertTrue(Files.exists(Path.of(uploadDir).toAbsolutePath().normalize()
                .resolve(saved.getPosterFile())));
        mockMvc.perform(get("/uploads/" + saved.getPosterFile()))
                .andExpect(status().isOk());
    }

    @Test
    void apiReturns401ForAnonymousAnd409ForDuplicateApplication() throws Exception {
        mockMvc.perform(post("/api/enrollments").param("postIds", "1"))
                .andExpect(status().isUnauthorized());

        Member member = saveMember("api-user");
        Post post = saveRecruit("api-post-author", 2);
        String basic = Base64.getEncoder().encodeToString(
                (member.getUsername() + ":week13-test-password")
                        .getBytes(StandardCharsets.UTF_8));

        mockMvc.perform(post("/api/enrollments")
                        .header("Authorization", "Basic " + basic)
                        .param("postIds", post.getId().toString()))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/enrollments")
                        .header("Authorization", "Basic " + basic)
                        .param("postIds", post.getId().toString()))
                .andExpect(status().isConflict());
        assertEquals(1, postRepository.findById(post.getId()).orElseThrow()
                .getAppliedCount());
        verify(messagingTemplate).convertAndSendToUser(
                org.mockito.ArgumentMatchers.eq(post.getAuthor().getUsername()),
                org.mockito.ArgumentMatchers.eq("/queue/notifications"),
                org.mockito.ArgumentMatchers.any(
                        com.example.demo.model.dto.Notification.class));
    }

    @Test
    void aFailedMultiPostConfirmationRollsBackEarlierApplicationsAndEvents() {
        Member member = saveMember("rollback-user");
        Post available = saveRecruit("rollback-author-a", 3);
        Post full = saveRecruit("rollback-author-b", 1);
        full.setAppliedCount(1);
        postRepository.saveAndFlush(full);

        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> enrollmentService.confirm(member.getUsername(),
                        List.of(available.getId(), full.getId())));

        assertFalse(enrollmentRepository.existsByMemberAndPost(member, available));
        assertEquals(0, postRepository.findById(available.getId()).orElseThrow()
                .getAppliedCount());
        verifyNoInteractions(messagingTemplate);
    }

    @Test
    void thirtyConcurrentMembersCannotExceedCapacity() throws Exception {
        Post post = saveRecruit("rush-author", 10);
        List<Member> members = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            members.add(saveMember("rush-user-" + i));
        }

        ExecutorService pool = Executors.newFixedThreadPool(30);
        try {
            List<Future<Boolean>> results = new ArrayList<>();
            for (Member member : members) {
                results.add(pool.submit(() -> {
                    try {
                        enrollmentService.confirm(member.getUsername(),
                                List.of(post.getId()));
                        return true;
                    } catch (IllegalStateException | DataIntegrityViolationException e) {
                        return false;
                    }
                }));
            }

            int accepted = 0;
            for (Future<Boolean> result : results) {
                if (result.get()) accepted++;
            }
            assertEquals(10, accepted);
            Post saved = postRepository.findById(post.getId()).orElseThrow();
            assertEquals(saved.getCapacity(), saved.getAppliedCount());
            assertEquals(10, enrollmentRepository.countByPost(saved));
            verify(messagingTemplate,
                    org.mockito.Mockito.times(10)).convertAndSend(
                            (String) org.mockito.ArgumentMatchers.eq("/topic/seats"),
                            (Object) org.mockito.ArgumentMatchers.any());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void requestsWithOppositePostOrderCompleteWithoutDeadlock() throws Exception {
        Member first = saveMember("order-user-a");
        Member second = saveMember("order-user-b");
        Post lowerId = saveRecruit("order-author-a", 3);
        Post higherId = saveRecruit("order-author-b", 3);
        List<Long> ids = List.of(lowerId.getId(), higherId.getId());
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> a = pool.submit(() ->
                    enrollmentService.confirm(first.getUsername(), ids));
            Future<Integer> b = pool.submit(() ->
                    enrollmentService.confirm(second.getUsername(),
                            List.of(ids.get(1), ids.get(0))));
            assertEquals(2, a.get(10, java.util.concurrent.TimeUnit.SECONDS));
            assertEquals(2, b.get(10, java.util.concurrent.TimeUnit.SECONDS));
            assertEquals(2, enrollmentRepository.countByPost(lowerId));
            assertEquals(2, enrollmentRepository.countByPost(higherId));
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void malformedApiRequestIs400AndUnknownBoardPostIs404() throws Exception {
        Member member = saveMember("invalid-api-user");
        String basic = Base64.getEncoder().encodeToString(
                (member.getUsername() + ":week13-test-password")
                        .getBytes(StandardCharsets.UTF_8));
        mockMvc.perform(post("/api/enrollments")
                        .header("Authorization", "Basic " + basic)
                        .param("postIds", "not-a-number"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/board/987654321").session(session(member)))
                .andExpect(status().isNotFound());
    }

    @Test
    void realtimeSubscriptionAllowsPublicSeatsAndOnlyPrivateSelfQueue() {
        assertTrue(WebSocketConfig.canSubscribeToDestination(
                "/topic/seats", null));
        assertTrue(WebSocketConfig.canSubscribeToDestination(
                "/user/queue/notifications", () -> "subscriber"));
        assertFalse(WebSocketConfig.canSubscribeToDestination(
                "/user/queue/notifications", null));
        assertFalse(WebSocketConfig.canSubscribeToDestination(
                "/user/owner/queue/notifications", () -> "subscriber"));
    }

    @Test
    void anonymousVisitorsCanReadBoardAndPublicApiButNotWrite() throws Exception {
        Post post = saveRecruit("public-board-author", 2);
        mockMvc.perform(get("/api/hello")).andExpect(status().isOk());
        mockMvc.perform(get("/board")).andExpect(status().isOk());
        mockMvc.perform(get("/board/{id}", post.getId()))
                .andExpect(status().isOk());
        mockMvc.perform(get("/board/write"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void cancellationIsOwnerScopedAndReleasesASeat() {
        Member owner = saveMember("cancel-owner");
        Member other = saveMember("cancel-other");
        Post post = saveRecruit("cancel-author", 2);
        enrollmentService.confirm(owner.getUsername(), List.of(post.getId()));
        var enrollment = enrollmentRepository
                .findByMember_UsernameOrderByIdDesc(owner.getUsername()).get(0);

        org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                () -> enrollmentService.cancel(other.getUsername(), enrollment.getId()));
        enrollmentService.cancel(owner.getUsername(), enrollment.getId());

        assertEquals(0, postRepository.findById(post.getId()).orElseThrow()
                .getAppliedCount());
        assertTrue(enrollmentRepository.findByMember_UsernameOrderByIdDesc(
                owner.getUsername()).isEmpty());
    }

    @Test
    void cartCanAddWithoutDuplicatesRemoveAndConfirm() throws Exception {
        Member member = saveMember("cart-user");
        Post post = saveRecruit("cart-author", 2);
        MockHttpSession session = session(member);

        String addToken = csrfToken("/board/" + post.getId(), session);
        mockMvc.perform(post("/cart/{id}", post.getId()).session(session)
                        .param("_csrf", addToken))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(post("/cart/{id}", post.getId()).session(session)
                        .param("_csrf", addToken))
                .andExpect(status().is3xxRedirection());
        String cartPage = mockMvc.perform(get("/cart").session(session))
                .andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString();
        assertTrue(cartPage.contains("1개"));

        String cartToken = csrfToken("/cart", session);
        mockMvc.perform(post("/cart/{id}/remove", post.getId()).session(session)
                        .param("_csrf", cartToken))
                .andExpect(status().is3xxRedirection());
        assertTrue(mockMvc.perform(get("/cart").session(session))
                .andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString().contains("0개"));

        addToken = csrfToken("/board/" + post.getId(), session);
        mockMvc.perform(post("/cart/{id}", post.getId()).session(session)
                        .param("_csrf", addToken))
                .andExpect(status().is3xxRedirection());
        cartToken = csrfToken("/cart", session);
        mockMvc.perform(post("/cart/confirm").session(session)
                        .param("_csrf", cartToken))
                .andExpect(status().is3xxRedirection());
        assertEquals(1, enrollmentRepository.countByPost(post));
        assertEquals(1, postRepository.findById(post.getId()).orElseThrow()
                .getAppliedCount());
    }

    @Test
    void recruitmentPostWithApplicantsCannotBeDeleted() throws Exception {
        Member author = saveMember("delete-author");
        Member applicant = saveMember("delete-applicant");
        Post post = saveRecruit(author, 2);
        enrollmentService.confirm(applicant.getUsername(), List.of(post.getId()));
        var authentication = new TestingAuthenticationToken(
                author.getUsername(), "",
                List.of(new SimpleGrantedAuthority("ROLE_USER")));
        org.springframework.security.core.context.SecurityContextHolder
                .getContext().setAuthentication(authentication);
        try {
            org.junit.jupiter.api.Assertions.assertThrows(IllegalStateException.class,
                    () -> postService.delete(post.getId()));
        } finally {
            org.springframework.security.core.context.SecurityContextHolder.clearContext();
        }
        assertTrue(postRepository.existsById(post.getId()));
        assertEquals(1, enrollmentRepository.countByPost(post));
    }

    private Member saveMember(String prefix) {
        Member member = new Member();
        member.setUsername(prefix + "-" + UUID.randomUUID().toString().substring(0, 6));
        member.setName("테스트 사용자");
        member.setPassword(passwordEncoder.encode("week13-test-password"));
        member.setRole("USER");
        return memberRepository.saveAndFlush(member);
    }

    private Post saveRecruit(String authorPrefix, int capacity) {
        return saveRecruit(saveMember(authorPrefix), capacity);
    }

    private Post saveRecruit(Member author, int capacity) {
        Post post = new Post();
        post.setTitle("모집 " + UUID.randomUUID());
        post.setContent("격리된 H2 테스트 모집글");
        post.setAuthor(author);
        post.setCreatedAt(java.time.LocalDateTime.now());
        post.setCapacity(capacity);
        return postRepository.saveAndFlush(post);
    }

    private MockHttpSession session(Member member) {
        List<SimpleGrantedAuthority> authorities = List.of(
                new SimpleGrantedAuthority("ROLE_" + member.getRole()));
        User principal = new User(member.getUsername(), member.getPassword(), authorities);
        SecurityContextImpl context = new SecurityContextImpl();
        context.setAuthentication(new TestingAuthenticationToken(principal, "", authorities));
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                context);
        return session;
    }

    private String csrfToken(String path, MockHttpSession session) throws Exception {
        MvcResult result = mockMvc.perform(get(path).session(session))
                .andExpect(status().isOk()).andReturn();
        Matcher matcher = CSRF_PATTERN.matcher(
                result.getResponse().getContentAsString());
        assertTrue(matcher.find(), "CSRF token should be rendered");
        HttpSession requestSession = result.getRequest().getSession(false);
        assertTrue(requestSession != null);
        return matcher.group(1);
    }

}
