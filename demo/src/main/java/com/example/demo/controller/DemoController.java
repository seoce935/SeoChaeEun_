package com.example.demo.controller;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

// 서비스 및 엔티티 패키지 경로에 맞게 확인 필요한 import
import com.example.demo.entity.TestDB;
import com.example.demo.service.TestService;

@Controller
public class DemoController {

    private final TestService testService;

    // TestService 의존성 주입
    @Autowired
    public DemoController(TestService testService) {
        this.testService = testService;
    }

    /* 기존 코드 주석 처리
    @GetMapping("hello")
    public String hello(Model model) {
        model.addAttribute("data", "반갑습니다.");
        return "hello";
    }

    @GetMapping("hello2")
    public String hello2(Model model) {
        model.addAttribute("data", "홍길동님.");
        return "hello2";
    }
    */

    // 다수 사용자 목록 조회
    @GetMapping("hello")
    public String hello(Model model) {
        List<TestDB> users = testService.findAll(); // 사용자 목록 전체 조회
        model.addAttribute("users", users);         // 모델에 사용자 목록 저장
        return "hello";
    }
}

// import com.example.demo.model.service.Testservice; // 최상단 서비스 클래스 연동 추가

// // 클래스 하단 작성
// @Autowired
// Testservice testService; // DemoController 클래스 아래 객체 주입

// // 하단에 맵핑 이어서 추가
//     @GetMapping("/testdb")
//     public String getAllTestDBs(Model model) {
//         TestDB test = testService.findByName("홍길동");
//         model.addAttribute("data4", test);
//         System.out.println("데이터 출력 디버그 : " + test);
//         return "testdb";
// }