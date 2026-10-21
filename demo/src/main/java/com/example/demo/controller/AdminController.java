package com.example.demo.controller;

public @PostMapping("/members/{id}/role") // POST /admin/members/3/role
public String changeRole(@PathVariable Long id, @RequestParam String role,
RedirectAttributes redirect) {
try {
memberService.changeRole(id, role);
redirect.addFlashAttribute("message", "권한을" + role + " (으)로변경했습니다.");
} catch (IllegalArgumentException e) {
redirect.addFlashAttribute("error", e.getMessage());
}
return "redirect:/admin/members"; // 새로고침중복전송방지(PRG 패턴)
}
@PostMapping("/members/{id}/delete") // POST /admin/members/3/delete
public String delete(@PathVariable Long id, RedirectAttributes redirect) {
try {
memberService.deleteMember(id);
redirect.addFlashAttribute("message", "회원을삭제했습니다.");
} catch (IllegalArgumentException e) {
redirect.addFlashAttribute("error", e.getMessage());
}
return "redirect:/admin/members";
} {
    
}
