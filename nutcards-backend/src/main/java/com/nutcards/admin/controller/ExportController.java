package com.nutcards.admin.controller;

import com.nutcards.admin.dto.StatItemVO;
import com.nutcards.admin.entity.User;
import com.nutcards.admin.repository.UserRepository;
import com.nutcards.admin.service.StatService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Excel 导出（需管理员登录） */
@RestController
@RequestMapping("/api/export")
@RequiredArgsConstructor
public class ExportController {

    private final UserRepository userRepository;
    private final StatService statService;

    /** 导出会员用户表 */
    @GetMapping("/users")
    public void exportUsers(HttpServletResponse response) throws IOException {
        List<User> users = userRepository.findAll();
        Workbook wb = new XSSFWorkbook();
        Sheet sheet = wb.createSheet("会员用户");
        String[] headers = {"ID", "OpenID", "昵称", "手机号", "等级", "门店ID", "注册时间"};
        Row head = sheet.createRow(0);
        for (int i = 0; i < headers.length; i++) head.createCell(i).setCellValue(headers[i]);
        int r = 1;
        for (User u : users) {
            Row row = sheet.createRow(r++);
            row.createCell(0).setCellValue(u.getId() == null ? 0 : u.getId());
            row.createCell(1).setCellValue(u.getOpenid() == null ? "" : u.getOpenid());
            row.createCell(2).setCellValue(u.getNickname() == null ? "" : u.getNickname());
            row.createCell(3).setCellValue(u.getPhone() == null ? "" : u.getPhone());
            row.createCell(4).setCellValue(u.getLevel() == null ? "" : u.getLevel());
            row.createCell(5).setCellValue(u.getStoreId() == null ? 0 : u.getStoreId());
            row.createCell(6).setCellValue(u.getCreatedAt() == null ? "" : u.getCreatedAt().toString());
        }
        for (int i = 0; i < headers.length; i++) sheet.autoSizeColumn(i);
        writeXlsx(response, wb, "会员用户表.xlsx");
    }

    /** 导出营收统计（按指定周期聚合） */
    @GetMapping("/stats")
    public void exportStats(@RequestParam(defaultValue = "month") String range,
                            HttpServletResponse response) throws IOException {
        List<StatItemVO> list = statService.salesStat(range, null, null, null);
        Workbook wb = new XSSFWorkbook();
        Sheet sheet = wb.createSheet("营收统计");
        String[] headers = {"周期", "订单/笔数", "次数", "金额(分)"};
        Row head = sheet.createRow(0);
        for (int i = 0; i < headers.length; i++) head.createCell(i).setCellValue(headers[i]);
        int r = 1;
        for (StatItemVO v : list) {
            Row row = sheet.createRow(r++);
            row.createCell(0).setCellValue(v.getPeriod());
            row.createCell(1).setCellValue(v.getOrderCount());
            row.createCell(2).setCellValue(v.getTotalTimes());
            row.createCell(3).setCellValue(v.getTotalAmount());
        }
        for (int i = 0; i < headers.length; i++) sheet.autoSizeColumn(i);
        writeXlsx(response, wb, "营收统计_" + range + ".xlsx");
    }

    private void writeXlsx(HttpServletResponse response, Workbook wb, String fileName) throws IOException {
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        String encoded = URLEncoder.encode(fileName, StandardCharsets.UTF_8).replace("+", "%20");
        response.setHeader("Content-Disposition", "attachment; filename*=UTF-8''" + encoded);
        wb.write(response.getOutputStream());
        wb.close();
    }
}
