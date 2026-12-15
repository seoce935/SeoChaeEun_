package com.example.demo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextImpl;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.example.demo.model.domain.Member;
import com.example.demo.model.repository.MemberRepository;

@SpringBootTest(properties = {
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "REMEMBER_ME_KEY=isolated-week-five-test-key"
})
@AutoConfigureMockMvc
class WeekFiveFeaturesIntegrationTest {

    private static final Pattern CSRF_PATTERN = Pattern.compile(
            "name=\"_csrf\" value=\"([^\"]+)\"");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private MemberRepository memberRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void navigationChangesWithAuthentication() throws Exception {
        String anonymousPage = mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(anonymousPage.contains("href=\"/login\""));
        assertFalse(anonymousPage.contains("action=\"/logout\""));

        MockHttpSession session = new MockHttpSession();
        SecurityContextImpl context = new SecurityContextImpl();
        context.setAuthentication(new TestingAuthenticationToken(
                "week5-nav-user", "",
                List.of(new SimpleGrantedAuthority("ROLE_USER"))));
        session.setAttribute(
                HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY,
                context);

        String authenticatedPage = mockMvc.perform(get("/").session(session))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(authenticatedPage.contains("week5-nav-user"));
        assertTrue(authenticatedPage.contains("action=\"/logout\""));
        assertFalse(authenticatedPage.contains("href=\"/login\""));
    }

    @Test
    void loginAndSignupRenderTheirAdditionalFields() throws Exception {
        String loginPage = mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(loginPage.contains("name=\"remember-me\""));

        String signupPage = mockMvc.perform(get("/signup"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(signupPage.contains("name=\"passwordConfirm\""));
    }

    @Test
    void passwordMismatchShowsErrorAndDoesNotSaveMember() throws Exception {
        String username = "week5-mismatch-user";
        SignupPage signupPage = openSignupPage();

        String response = mockMvc.perform(post("/signup")
                        .session(signupPage.session())
                        .param("_csrf", signupPage.csrfToken())
                        .param("username", username)
                        .param("name", "테스트")
                        .param("password", "password123")
                        .param("passwordConfirm", "password456"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertTrue(response.contains("비밀번호가 일치하지 않습니다."));
        assertFalse(memberRepository.existsByUsername(username));
    }

    @Test
    void matchingPasswordsSaveBcryptPassword() throws Exception {
        String username = "week5-matching-user";
        SignupPage signupPage = openSignupPage();

        mockMvc.perform(post("/signup")
                        .session(signupPage.session())
                        .param("_csrf", signupPage.csrfToken())
                        .param("username", username)
                        .param("name", "테스트")
                        .param("password", "password123")
                        .param("passwordConfirm", "password123"))
                .andExpect(status().is3xxRedirection());

        Member saved = memberRepository.findByUsername(username).orElseThrow();
        assertTrue(passwordEncoder.matches("password123", saved.getPassword()));
        assertFalse("password123".equals(saved.getPassword()));
    }

    @Test
    void rememberMeCookieAuthenticatesANewRequestAndLastsSevenDays()
            throws Exception {
        Member member = new Member();
        member.setUsername("week5-remember-user");
        member.setName("기억 사용자");
        member.setPassword(passwordEncoder.encode("password123"));
        member.setRole("USER");
        memberRepository.save(member);

        SignupPage loginPage = openLoginPage();
        MvcResult login = mockMvc.perform(post("/login")
                        .session(loginPage.session())
                        .param("_csrf", loginPage.csrfToken())
                        .param("username", member.getUsername())
                        .param("password", "password123")
                        .param("remember-me", "on"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        Cookie rememberCookie = login.getResponse().getCookie("remember-me");
        assertNotNull(rememberCookie);
        assertEquals(7 * 24 * 60 * 60, rememberCookie.getMaxAge());

        String pageAfterSessionLoss = mockMvc.perform(
                        get("/mypage").cookie(rememberCookie))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertTrue(pageAfterSessionLoss.contains(member.getUsername()));
    }

    private SignupPage openSignupPage() throws Exception {
        return openPage("/signup");
    }

    private SignupPage openLoginPage() throws Exception {
        return openPage("/login");
    }

    private SignupPage openPage(String path) throws Exception {
        MvcResult result = mockMvc.perform(get(path))
                .andExpect(status().isOk())
                .andReturn();
        Matcher matcher = CSRF_PATTERN.matcher(
                result.getResponse().getContentAsString());
        assertTrue(matcher.find(), "CSRF hidden field should be rendered");
        HttpSession session = result.getRequest().getSession(false);
        assertNotNull(session);
        return new SignupPage((MockHttpSession) session, matcher.group(1));
    }

    private record SignupPage(MockHttpSession session, String csrfToken) {
    }
}
