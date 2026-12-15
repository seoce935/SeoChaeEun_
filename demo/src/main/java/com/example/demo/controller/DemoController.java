package com.example.demo.controller;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import com.example.demo.model.domain.TestDB;
import com.example.demo.model.service.TestService;


// import com.example.demo.model.service.Testservice; // 최상단 서비스 클래스 연동 추가

@Controller
public class DemoController {

    private final TestService testService;

    // TestService 의존성 주입
    @Autowired
    public DemoController(TestService testService) {
        this.testService = testService;
    }

    @GetMapping("/testdb")
    public String getAllTestDBs(Model model) {
        List<TestDB> users = testService.findAll();
        model.addAttribute("users", users);
        return "testdb";
    }

    // // 클래스 하단 작성
    // @Autowired
    // Testservice testService; // DemoController 클래스 아래 객체 주입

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

    // // 다수 사용자 목록 조회
    // @GetMapping("hello")
    // public String hello(Model model) {
    //     List<TestDB> users = testService.findAll(); // 사용자 목록 전체 조회
    //     model.addAttribute("users", users);         // 모델에 사용자 목록 저장
    //     return "hello";
    // }

    // // 하단에 맵핑 이어서 추가
    // @GetMapping("/testdb")
    // public String getAllTestDBs(Model model) {
    //     TestDB test = testService.findByName("홍길동");
    //     model.addAttribute("data4", test);
    //     System.out.println("데이터 출력 디버그 : " + test);
    //     return "testdb";
    // }
}
