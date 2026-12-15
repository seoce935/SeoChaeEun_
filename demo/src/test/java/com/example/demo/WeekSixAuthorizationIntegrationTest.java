package com.example.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.example.demo.model.domain.Member;
import com.example.demo.model.repository.MemberRepository;

@SpringBootTest(properties = {
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "REMEMBER_ME_KEY=isolated-week-six-test-key"
})
@AutoConfigureMockMvc
class WeekSixAuthorizationIntegrationTest {

    private static final Pattern CSRF_PATTERN = Pattern.compile(
            "name=\"_csrf\" value=\"([^\"]+)\"");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Test
    void userCanOpenMypageButGetsForbiddenOnTestdb() throws Exception {
        Member user = saveMember("USER");
        MockHttpSession userSession = session(user);

        String mypage = mockMvc.perform(get("/mypage").session(userSession))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(mypage.contains(user.getUsername()));
        assertTrue(mypage.contains(user.getName()));
        assertTrue(mypage.contains("회원 번호"));
        assertTrue(mypage.contains("로그인 사용자"));

        mockMvc.perform(get("/testdb").session(userSession))
                .andExpect(status().isForbidden());
    }

    @Test
    void mypageReturnsNotFoundWhenTheAuthenticatedMemberNoLongerExists()
            throws Exception {
        Member missingMember = new Member();
        missingMember.setUsername("deleted-member-" + UUID.randomUUID());
        missingMember.setRole("USER");
        MockHttpSession missingMemberSession = session(missingMember);

        mockMvc.perform(get("/mypage").session(missingMemberSession))
                .andExpect(status().isNotFound());
    }

    @Test
    void managerCanOpenTestdbButNotAdminPages() throws Exception {
        MockHttpSession managerSession = session(saveMember("MANAGER"));

        mockMvc.perform(get("/testdb").session(managerSession))
                .andExpect(status().isOk());
        mockMvc.perform(get("/admin/members").session(managerSession))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanOpenMemberManagement() throws Exception {
        MockHttpSession adminSession = session(saveMember("ADMIN"));
        mockMvc.perform(get("/admin/members").session(adminSession))
                .andExpect(status().isOk());
    }

    @Test
    void adminCanChangeAnotherMembersRole() throws Exception {
        Member admin = saveMember("ADMIN");
        Member target = saveMember("USER");
        MockHttpSession adminSession = session(admin);
        String csrf = csrfToken("/admin/members", adminSession);

        mockMvc.perform(post("/admin/members/{id}/role", target.getId())
                        .session(adminSession)
                        .param("_csrf", csrf)
                        .param("role", "MANAGER"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/members"));

        assertEquals("MANAGER", memberRepository.findById(target.getId())
                .orElseThrow().getRole());
    }

    @Test
    void adminCannotChangeOwnRoleOrDeleteOwnAccount() throws Exception {
        Member admin = saveMember("ADMIN");
        MockHttpSession adminSession = session(admin);
        String csrf = csrfToken("/admin/members", adminSession);
        String expectedMessage = "자기 자신의 권한 변경·삭제는 할 수 없습니다.";

        mockMvc.perform(post("/admin/members/{id}/role", admin.getId())
                        .session(adminSession)
                        .param("_csrf", csrf)
                        .param("role", "USER"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("error", expectedMessage));
        assertEquals("ADMIN", memberRepository.findById(admin.getId())
                .orElseThrow().getRole());

        mockMvc.perform(post("/admin/members/{id}/delete", admin.getId())
                        .session(adminSession)
                        .param("_csrf", csrf))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("error", expectedMessage));
        assertTrue(memberRepository.existsById(admin.getId()));
    }

    @Test
    void memberManagementMenuIsVisibleOnlyToAdmin() throws Exception {
        for (String role : List.of("USER", "MANAGER")) {
            String page = mockMvc.perform(get("/").session(session(saveMember(role))))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertFalse(page.contains("href=\"/admin/members\""), role);
        }

        String adminPage = mockMvc.perform(get("/")
                        .session(session(saveMember("ADMIN"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(adminPage.contains("href=\"/admin/members\""));
    }

    @Test
    void homeKeepsHeroAndTopNavigationInTheRequestedOrder() throws Exception {
        String guestPage = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String guestNav = guestPage.substring(
                guestPage.indexOf("<nav class=\"navbar"),
                guestPage.indexOf("</nav>") + 6);
        assertTrue(guestNav.contains("href=\"/login\""));
        assertTrue(guestNav.indexOf("First") < guestNav.indexOf("홈페이지"));
        assertTrue(guestNav.indexOf("홈페이지") < guestNav.indexOf("소개"));
        assertTrue(guestNav.indexOf("소개") < guestNav.indexOf("기술"));
        assertTrue(guestNav.indexOf("기술") < guestNav.indexOf("프로젝트"));
        assertTrue(guestNav.indexOf("프로젝트") < guestNav.indexOf("연락처"));
        assertTrue(guestPage.contains("안녕하세요, 여러분!"));
        assertTrue(guestPage.contains("저는 웹 풀스택 개발자입니다."));
        assertTrue(guestPage.contains("/images/profile.png"));
        assertTrue(guestPage.contains(
                "/images/portrait-happy-excited-man-holding-laptop-computer.png"));

        Member user = saveMember("USER");
        String signedInPage = mockMvc.perform(get("/").session(session(user)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String signedInNav = signedInPage.substring(
                signedInPage.indexOf("<nav class=\"navbar"),
                signedInPage.indexOf("</nav>") + 6);
        assertTrue(signedInNav.contains(user.getUsername()));
        assertTrue(signedInNav.contains("USER"));
        assertTrue(signedInNav.contains("로그아웃"));
        assertFalse(signedInNav.contains("href=\"/login\""));
    }

    private Member saveMember(String role) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Member member = new Member();
        member.setUsername("week6-" + role.toLowerCase() + "-" + suffix);
        member.setName("테스트 " + role);
        member.setPassword("not-used-by-auth-filter");
        member.setRole(role);
        return memberRepository.save(member);
    }

    private MockHttpSession session(Member member) {
        SecurityContextImpl context = new SecurityContextImpl();
        List<SimpleGrantedAuthority> authorities = List.of(
                new SimpleGrantedAuthority("ROLE_" + member.getRole()));
        User principal = new User(
                member.getUsername(), "test-only", authorities);
        context.setAuthentication(new TestingAuthenticationToken(
                principal, "", authorities));
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                context);
        return session;
    }

    private String csrfToken(String path, MockHttpSession session)
            throws Exception {
        MvcResult result = mockMvc.perform(get(path).session(session))
                .andExpect(status().isOk())
                .andReturn();
        Matcher matcher = CSRF_PATTERN.matcher(
                result.getResponse().getContentAsString());
        assertTrue(matcher.find(), "CSRF hidden field should be rendered");
        HttpSession requestSession = result.getRequest().getSession(false);
        assertNotNull(requestSession);
        return matcher.group(1);
    }
}
