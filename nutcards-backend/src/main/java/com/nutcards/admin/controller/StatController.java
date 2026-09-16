package com.nutcards.admin.controller;

import com.nutcards.admin.dto.ApiResult;
import com.nutcards.admin.dto.StatItemVO;
import com.nutcards.admin.service.StatService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/stats")
@RequiredArgsConstructor
public class StatController {

    private final StatService statService;

    /** 次卡售出统计：range = day | week | month | year；可选 start/end（yyyy-MM-dd）自定义时间段，提供后按天聚合 */
    @GetMapping("/sales")
    public ApiResult<List<StatItemVO>> sales(@RequestParam(defaultValue = "day") String range,
                                             @RequestParam(required = false) Long storeId,
                                             @RequestParam(required = false) String start,
                                             @RequestParam(required = false) String end) {
        if (!isValidRange(range)) {
            return ApiResult.fail("range 仅支持 day/week/month/year");
        }
        try {
            LocalDate sd = (start == null || start.isBlank()) ? null : LocalDate.parse(start);
            LocalDate ed = (end == null || end.isBlank()) ? null : LocalDate.parse(end);
            return ApiResult.ok(statService.salesStat(range, storeId, sd, ed));
        } catch (Exception e) {
            return ApiResult.fail("日期格式错误，应为 yyyy-MM-dd");
        }
    }

    /** 消费流水统计：range = day | week | month | year；可选 start/end（yyyy-MM-dd）自定义时间段，提供后按天聚合 */
    @GetMapping("/flow")
    public ApiResult<List<StatItemVO>> flow(@RequestParam(defaultValue = "day") String range,
                                            @RequestParam(required = false) Long storeId,
                                            @RequestParam(required = false) String start,
                                            @RequestParam(required = false) String end) {
        if (!isValidRange(range)) {
            return ApiResult.fail("range 仅支持 day/week/month/year");
        }
        try {
            LocalDate sd = (start == null || start.isBlank()) ? null : LocalDate.parse(start);
            LocalDate ed = (end == null || end.isBlank()) ? null : LocalDate.parse(end);
            return ApiResult.ok(statService.flowStat(range, storeId, sd, ed));
        } catch (Exception e) {
            return ApiResult.fail("日期格式错误，应为 yyyy-MM-dd");
        }
    }

    /** 总览数据，可选 storeId 按门店筛选；可选 start/end（yyyy-MM-dd）按时间段过滤 */
    @GetMapping("/summary")
    public ApiResult<Map<String, Object>> summary(@RequestParam(required = false) Long storeId,
                                                  @RequestParam(required = false) String start,
                                                  @RequestParam(required = false) String end) {
        try {
            LocalDate sd = (start == null || start.isBlank()) ? null : LocalDate.parse(start);
            LocalDate ed = (end == null || end.isBlank()) ? null : LocalDate.parse(end);
            return ApiResult.ok(statService.summary(storeId, sd, ed));
        } catch (Exception e) {
            return ApiResult.fail("日期格式错误，应为 yyyy-MM-dd");
        }
    }

    private boolean isValidRange(String range) {
        return range != null && (range.equals("day") || range.equals("week")
                || range.equals("month") || range.equals("year"));
    }
}
