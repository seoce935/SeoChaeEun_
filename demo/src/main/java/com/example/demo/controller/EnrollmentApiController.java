@RestController // [13주차] 단계 1 : 신청 API (Postman · 동시 신청 실험용)
@RequestMapping("/api/enrollments")
public class EnrollmentApiController {
@Autowired
private EnrollmentService enrollmentService;

@PostMapping // POST /api/enrollments?postIds=3 (여러 개는 3,4) — 7주차 Basic 인증으로 로그인
public Map<String, Object> enroll(@RequestParam List<Long> postIds, Principal principal) {
int count = enrollmentService.confirm(principal.getName(), postIds); // 11주차 신청 확정 그대로
return Map.of("username", principal.getName(), "message", count + "개 모집글 신청이 확정되었습니다.");
}
}