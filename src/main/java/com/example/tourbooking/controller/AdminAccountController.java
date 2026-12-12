package com.example.tourbooking.controller;

import com.example.tourbooking.entity.Account;
import com.example.tourbooking.repository.AccountRepository;
import com.example.tourbooking.service.OrderService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/accounts")
public class AdminAccountController {
    @Autowired private AccountRepository repo;
    @Autowired private OrderService orderService;
    @Autowired private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("accounts", repo.findAll());
        return "admin/accounts";
    }

    @GetMapping("/new")
    public String createForm(Model model) {
        Account a = new Account();
        a.setRole("user");
        model.addAttribute("account", a);
        return "admin/account-form";
    }

    @GetMapping("/edit/{id}")
    public String editForm(@PathVariable Long id, Model model) {
        model.addAttribute("account", find(id));
        return "admin/account-form";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        model.addAttribute("account", find(id));
        model.addAttribute("orders", orderService.getAllOrders().stream()
            .filter(o -> o.getAccount() != null && id.equals(o.getAccount().getId())).toList());
        return "admin/account-detail";
    }

    @PostMapping("/save")
    public String save(@RequestParam(required = false) Long id, @RequestParam String fullName,
                       @RequestParam String email, @RequestParam(required = false) String phone,
                       @RequestParam String role, @RequestParam(required = false) String password,
                       Model model) {
        Account a = id == null ? new Account() : find(id);
        String mail = email.trim();
        boolean duplicated = repo.findAll().stream()
            .anyMatch(x -> !x.getId().equals(id) && mail.equalsIgnoreCase(x.getEmail()));
        String error = null;
        if (duplicated) error = "Email đã được sử dụng";
        else if (id == null && (password == null || password.length() < 8)) error = "Mật khẩu cần ít nhất 8 ký tự";
        else if (id != null && password != null && !password.isBlank() && password.length() < 8) error = "Mật khẩu cần ít nhất 8 ký tự";
        else if (isLastAdmin(a) && !"ADMIN".equalsIgnoreCase(role)) error = "Không thể hạ quyền admin cuối cùng";

        if (error != null) {
            // trả lại dữ liệu đã nhập, không lưu vào DB
            Account form = new Account(fullName, mail, null, phone, role, a.getStatus());
            form.setId(id);
            model.addAttribute("account", form);
            model.addAttribute("error", error);
            return "admin/account-form";
        }
        a.setFullName(fullName.trim());
        a.setEmail(mail);
        a.setPhone(phone);
        a.setRole(role);
        if (a.getStatus() == null) a.setStatus("active");
        if (password != null && !password.isBlank()) a.setPassword(encode(password));
        repo.save(a);
        return "redirect:/admin/accounts";
    }

    @PostMapping("/{id}/toggle-lock")
    public String toggleLock(@PathVariable Long id, RedirectAttributes ra) {
        Account a = find(id);
        if (isLastAdmin(a)) {
            ra.addFlashAttribute("error", "Không thể khoá admin cuối cùng");
        } else {
            a.setStatus("LOCKED".equals(a.getStatus()) ? "active" : "LOCKED");
            repo.save(a);
        }
        return "redirect:/admin/accounts";
    }

    private String encode(String raw) { return passwordEncoder.encode(raw); }

    private boolean isLastAdmin(Account a) {
        return a.getId() != null && "ADMIN".equalsIgnoreCase(a.getRole()) && !"LOCKED".equals(a.getStatus())
            && repo.findAll().stream().filter(x -> "ADMIN".equalsIgnoreCase(x.getRole()) && !"LOCKED".equals(x.getStatus())).count() <= 1;
    }

    private Account find(Long id) {
        return repo.findById(id).orElseThrow(() -> new IllegalArgumentException("Không có tài khoản " + id));
    }
}
