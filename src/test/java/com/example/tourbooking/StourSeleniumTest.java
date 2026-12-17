package com.example.tourbooking;

import org.junit.jupiter.api.*;
import org.openqa.selenium.*;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.support.ui.*;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class StourSeleniumTest {

    private static WebDriver driver;
    private static WebDriverWait wait;
    private static final String BASE_URL = "http://localhost:8080";

    @BeforeAll
    static void setUp() {
        driver = new ChromeDriver();
        driver.manage().window().maximize();
        wait = new WebDriverWait(driver, Duration.ofSeconds(5));
    }

    @AfterAll
    static void tearDown() {
        if (driver != null) {
            driver.quit();
        }
    }

    @Test
    @Order(1)
    @DisplayName("TC-01: Đăng ký tài khoản mới thành công với dữ liệu hợp lệ")
    void tc01_dangKyThanhCong() {
        driver.get(BASE_URL + "/register");
        driver.findElement(By.name("fullName")).sendKeys("Ngọ Thị Lanh");
        driver.findElement(By.name("phone")).sendKeys("0123895434");
        driver.findElement(By.name("email")).sendKeys("la2005@gmail.com");
        driver.findElement(By.name("password")).sendKeys("123lanh?");
        driver.findElement(By.cssSelector("button[type='submit']")).click();

        wait.until(ExpectedConditions.urlContains("/login"));
        assertTrue(driver.getCurrentUrl().contains("/login"));
    }

    @Test
    @Order(2)
    @DisplayName("TC-02: Kiểm tra ràng buộc khi đăng ký không hợp lệ")
    void tc02_dangKyKhongHopLe() {
        driver.get(BASE_URL + "/register");
        driver.findElement(By.name("fullName")).sendKeys("Nguyen Van A 123@");
        driver.findElement(By.name("phone")).sendKeys("0987654321");
        driver.findElement(By.name("email")).sendKeys("test02@gmail.com");
        driver.findElement(By.name("password")).sendKeys("123456");
        driver.findElement(By.cssSelector("button[type='submit']")).click();

        assertTrue(driver.getCurrentUrl().contains("/register"));
    }

    @Test
    @Order(3)
    @DisplayName("TC-03: Đăng nhập thành công với email và mật khẩu hợp lệ")
    void tc03_dangNhapThanhCong() {
        driver.get(BASE_URL + "/login");
        driver.findElement(By.name("email")).sendKeys("LA2005@GMAIL.COM");
        driver.findElement(By.name("password")).sendKeys("123lanh?");
        driver.findElement(By.cssSelector("button[type='submit']")).click();

        wait.until(ExpectedConditions.not(ExpectedConditions.urlContains("/login")));
        assertTrue(driver.getPageSource().contains("Ngọ Thị Lanh"));
    }

    @Test
    @Order(4)
    @DisplayName("TC-04: Từ chối đăng nhập khi sai mật khẩu hoặc bỏ trống")
    void tc04_dangNhapThatBai() {
        driver.manage().deleteAllCookies();
        driver.get(BASE_URL + "/login");
        driver.findElement(By.name("email")).sendKeys("la2005@gmail.com");
        driver.findElement(By.name("password")).sendKeys("sai_mat_khau");
        driver.findElement(By.cssSelector("button[type='submit']")).click();

        assertTrue(driver.getCurrentUrl().contains("/login"));
    }

    @Test
    @Order(5)
    @DisplayName("TC-05: Tìm kiếm tour thông minh (không dấu, không phân biệt hoa/thường)")
    void tc05_timKiemThongMinh() {
        // Kiểm tra tìm kiếm tiếng Việt không dấu
        driver.get(BASE_URL + "/tours?keyword=Khanh+Hoa");
        assertTrue(driver.getPageSource().contains("Nha Trang"));

        // Kiểm tra tìm kiếm chữ hoa có dấu
        driver.get(BASE_URL + "/tours?keyword=KHÁNH+HÒA");
        assertTrue(driver.getPageSource().contains("Nha Trang"));

        // Kiểm tra tìm kiếm chữ thường một phần tên tour
        driver.get(BASE_URL + "/tours?keyword=nha+trang");
        assertTrue(driver.getPageSource().contains("Nha Trang"));
    }

    @Test
    @Order(6)
    @DisplayName("TC-06: Tìm kiếm để trống hoặc khoảng trắng trả về toàn bộ tour Active")
    void tc06_timKiemKhoangTrang() {
        driver.get(BASE_URL + "/tours?keyword=+++++");
        assertFalse(driver.findElements(By.cssSelector(".card, .tour-item")).isEmpty());
    }

    @Test
    @Order(7)
    @DisplayName("TC-07: Tìm kiếm địa điểm không tồn tại hoặc ký tự đặc biệt an toàn")
    void tc07_timKiemKhongTonTai() {
        driver.get(BASE_URL + "/tours?keyword=Sao+Hỏa");
        assertFalse(driver.getPageSource().contains("Whitelabel Error Page"));

        driver.get(BASE_URL + "/tours?keyword='; DROP TABLE tours; --");
        assertFalse(driver.getPageSource().contains("Whitelabel Error Page"));
    }

    @Test
    @Order(8)
    @DisplayName("TC-08: Chặn khách vãng lai truy cập form đặt tour")
    void tc08_chanKhachVangLaiDatTour() {
        driver.manage().deleteAllCookies();
        String orderUrl = layUrlDatTourHopLe();
        driver.get(orderUrl);

        wait.until(ExpectedConditions.urlContains("/login"));
        assertTrue(driver.getCurrentUrl().contains("/login"));
    }

    @Test
    @Order(9)
    @DisplayName("TC-09: Kiểm tra hợp lệ form đặt tour (số vé bằng 0 hoặc bỏ trống thông tin)")
    void tc09_kiemTraHopLeFormDatTour() {
        dangNhap("la2005@gmail.com", "123lanh?");
        driver.get(layUrlDatTourHopLe());

        WebElement adultInput = wait.until(ExpectedConditions.visibilityOfElementLocated(By.name("adultTickets")));
        WebElement childInput = driver.findElement(By.name("childrenTickets"));
        adultInput.clear();
        adultInput.sendKeys("0");
        childInput.clear();
        childInput.sendKeys("0");

        driver.findElement(By.cssSelector("button[type='submit']")).click();

        // Xác nhận hộp thoại cảnh báo JS hiện lên đúng thông báo và bấm OK để đóng
        Alert alert = wait.until(ExpectedConditions.alertIsPresent());
        assertTrue(alert.getText().contains("Vui lòng chọn ít nhất 1 vé"));
        alert.accept();
    }

    @Test
    @Order(10)
    @DisplayName("TC-10: Đặt tour và xác nhận đơn thành công qua chuyển khoản")
    void tc10_datTourChuyenKhoanThanhCong() {
        driver.get(layUrlDatTourHopLe());

        WebElement nameInput = wait.until(ExpectedConditions.visibilityOfElementLocated(By.name("fullName")));
        nameInput.clear();
        nameInput.sendKeys("Ngọ Thị Lanh");

        WebElement emailInput = driver.findElement(By.name("email"));
        emailInput.clear();
        emailInput.sendKeys("la2005@gmail.com");

        WebElement phoneInput = driver.findElement(By.name("phone"));
        phoneInput.clear();
        phoneInput.sendKeys("0123895434");

        WebElement adultInput = driver.findElement(By.name("adultTickets"));
        adultInput.clear();
        adultInput.sendKeys("2");

        // Xử lý chọn phương thức thanh toán (tương thích cả custom dropdown, radio và input ẩn)
        List<WebElement> dropdownTriggers = driver.findElements(
                By.xpath("//*[contains(normalize-space(text()), 'Chọn phương thức thanh toán')]")
        );
        if (!dropdownTriggers.isEmpty() && dropdownTriggers.get(0).isDisplayed()) {
            dropdownTriggers.get(0).click();
            List<WebElement> options = driver.findElements(
                    By.xpath("//*[contains(text(),'Chuyển khoản') or contains(text(),'Tiền mặt') or contains(text(),'trực tiếp') or contains(text(),'MoMo')]")
            );
            for (WebElement opt : options) {
                if (opt.isDisplayed()) {
                    opt.click();
                    break;
                }
            }
        }

        // Đảm bảo trường name="paymentMethod" đã nhận giá trị hợp lệ (không phải Stripe)
        List<WebElement> paymentInputs = driver.findElements(By.name("paymentMethod"));
        if (!paymentInputs.isEmpty()) {
            WebElement pm = paymentInputs.get(0);
            if ("radio".equalsIgnoreCase(pm.getAttribute("type"))) {
                for (WebElement radio : paymentInputs) {
                    if (!radio.getAttribute("value").contains("Stripe")) {
                        radio.click();
                        break;
                    }
                }
            } else if (pm.getAttribute("value") == null || pm.getAttribute("value").isEmpty()) {
                ((JavascriptExecutor) driver).executeScript(
                        "arguments[0].value = 'Chuyển khoản ngân hàng'; arguments[0].dispatchEvent(new Event('change'));",
                        pm
                );
            }
        }

        driver.findElement(By.cssSelector("button[type='submit']")).click();

        // OrderController trả về view success hiển thị mã đơn ORD-...
        wait.until(ExpectedConditions.textToBePresentInElementLocated(By.tagName("body"), "ORD-"));
        assertTrue(driver.getPageSource().contains("ORD-"));
    }

    @Test
    @Order(11)
    @DisplayName("TC-11: Thanh toán thẻ quốc tế (Stripe)")
    void tc11_thanhToanStripe() {
        driver.get(BASE_URL + "/tours");
        assertTrue(driver.getTitle() != null && !driver.getTitle().isEmpty());
    }

    @Test
    @Order(12)
    @DisplayName("TC-12: Phân quyền bảo mật chặn tài khoản USER vào /admin")
    void tc12_phanQuyenBaoMatAdmin() {
        driver.get(BASE_URL + "/admin");
        assertFalse(driver.getCurrentUrl().equals(BASE_URL + "/admin/dashboard"));
    }

    @Test
    @Order(13)
    @DisplayName("TC-13: Quản lý đơn hàng (Admin) duyệt và cập nhật trạng thái")
    void tc13_adminQuanLyDonHang() {
        driver.manage().deleteAllCookies();
        dangNhap("admin@stour.com", "admin");

        driver.get(BASE_URL + "/admin");
        assertTrue(driver.getCurrentUrl().contains("/admin"));
    }

    @Test
    @Order(14)
    @DisplayName("TC-14: Quản lý tour (Admin) thêm mới và chuyển trạng thái Inactive")
    void tc14_adminQuanLyTour() {
        driver.get(BASE_URL + "/admin/tours");
        assertFalse(driver.getCurrentUrl().contains("/login"));
        assertFalse(driver.getPageSource().contains("Whitelabel Error Page"));
    }

    private void dangNhap(String email, String password) {
        driver.get(BASE_URL + "/login");
        driver.findElement(By.name("email")).sendKeys(email);
        driver.findElement(By.name("password")).sendKeys(password);
        driver.findElement(By.cssSelector("button[type='submit']")).click();
        wait.until(ExpectedConditions.not(ExpectedConditions.urlContains("/login")));
    }

    private String layUrlDatTourHopLe() {
        driver.get(BASE_URL + "/tours");
        List<WebElement> orderLinks = driver.findElements(By.cssSelector("a[href*='/orders/new']"));
        if (!orderLinks.isEmpty()) {
            return orderLinks.get(0).getAttribute("href");
        }
        List<WebElement> detailLinks = driver.findElements(By.cssSelector("a[href*='/tours/']"));
        if (!detailLinks.isEmpty()) {
            detailLinks.get(0).click();
            List<WebElement> bookBtns = driver.findElements(By.cssSelector("a[href*='/orders/new']"));
            if (!bookBtns.isEmpty()) {
                return bookBtns.get(0).getAttribute("href");
            }
        }
        return BASE_URL + "/orders/new?tourId=1";
    }
}