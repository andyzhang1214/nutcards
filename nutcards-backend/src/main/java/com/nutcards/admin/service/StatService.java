package com.nutcards.admin.service;

import com.nutcards.admin.dto.StatItemVO;
import com.nutcards.admin.entity.ConsumeRecord;
import com.nutcards.admin.entity.RechargeOrder;
import com.nutcards.admin.repository.ConsumeRecordRepository;
import com.nutcards.admin.repository.RechargeOrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.WeekFields;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class StatService {

    private final RechargeOrderRepository orderRepository;
    private final ConsumeRecordRepository recordRepository;

    /** 次卡售出统计（仅已支付订单），按日/周/月/年聚合，可按门店筛选；start/end 非空时按天聚合 */
    public List<StatItemVO> salesStat(String range, Long storeId, LocalDate start, LocalDate end) {
        List<RechargeOrder> orders = orderRepository.findByPayStatus("PAID");
        if (storeId != null) orders = orders.stream().filter(o -> storeId.equals(o.getStoreId())).toList();
        List<Point> points = orders.stream()
                .map(o -> new Point(o.getCreatedAt(), o.getTimes(), o.getPayAmount() > 0 ? o.getPayAmount() : o.getAmount()))
                .toList();
        return aggregate(points, range, start, end);
    }

    /** 消费流水统计（仅核销记录），按日/周/月/年聚合，可按门店筛选；start/end 非空时按天聚合 */
    public List<StatItemVO> flowStat(String range, Long storeId, LocalDate start, LocalDate end) {
        List<ConsumeRecord> all = recordRepository.findAll();
        List<Point> points = all.stream()
                .filter(r -> "CONSUME".equals(r.getType()))
                .filter(r -> storeId == null || storeId.equals(r.getStoreId()))
                .map(r -> new Point(r.getCreatedAt(), r.getUsedTimes(), 0))
                .toList();
        return aggregate(points, range, start, end);
    }

    /** 总览数据，可按门店筛选；start/end 非空时按时间段过滤 */
    public Map<String, Object> summary(Long storeId, LocalDate start, LocalDate end) {
        LocalDateTime startDT = start != null ? start.atStartOfDay() : null;
        LocalDateTime endDT = end != null ? end.atTime(23, 59, 59) : null;
        Map<String, Object> m = new LinkedHashMap<>();
        List<RechargeOrder> paid = orderRepository.findByPayStatus("PAID");
        if (storeId != null) paid = paid.stream().filter(o -> storeId.equals(o.getStoreId())).toList();
        if (startDT != null) paid = paid.stream().filter(o -> o.getCreatedAt() != null && !o.getCreatedAt().isBefore(startDT)).toList();
        if (endDT != null) paid = paid.stream().filter(o -> o.getCreatedAt() != null && !o.getCreatedAt().isAfter(endDT)).toList();
        m.put("rechargeOrderCount", paid.size());
        m.put("paidSalesAmount", paid.stream().mapToLong(o -> o.getPayAmount() > 0 ? o.getPayAmount() : o.getAmount()).sum());
        m.put("paidSalesTimes", paid.stream().mapToInt(RechargeOrder::getTimes).sum());
        m.put("consumeTimes", recordRepository.findAll().stream()
                .filter(r -> "CONSUME".equals(r.getType()))
                .filter(r -> storeId == null || storeId.equals(r.getStoreId()))
                .filter(r -> startDT == null || (r.getCreatedAt() != null && !r.getCreatedAt().isBefore(startDT)))
                .filter(r -> endDT == null || (r.getCreatedAt() != null && !r.getCreatedAt().isAfter(endDT)))
                .mapToInt(ConsumeRecord::getUsedTimes).sum());
        return m;
    }

    private List<StatItemVO> aggregate(List<Point> points, String range, LocalDate start, LocalDate end) {
        LocalDateTime startDT = start != null ? start.atStartOfDay() : null;
        LocalDateTime endDT = end != null ? end.atTime(23, 59, 59) : null;
        boolean custom = start != null || end != null;
        TreeMap<String, StatItemVO> map = new TreeMap<>();
        for (Point p : points) {
            if (startDT != null && p.time().isBefore(startDT)) continue;
            if (endDT != null && p.time().isAfter(endDT)) continue;
            // 自定义日期范围：精细到天
            String period = custom
                    ? p.time().toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
                    : periodKey(p.time(), range);
            StatItemVO vo = map.computeIfAbsent(period, k -> new StatItemVO(k, 0, 0, 0));
            vo.setOrderCount(vo.getOrderCount() + 1);
            vo.setTotalTimes(vo.getTotalTimes() + p.times());
            vo.setTotalAmount(vo.getTotalAmount() + p.amount());
        }
        return new ArrayList<>(map.values());
    }

    private String periodKey(LocalDateTime time, String range) {
        LocalDate d = time.toLocalDate();
        return switch (range == null ? "day" : range) {
            case "week" -> {
                WeekFields wf = WeekFields.ISO;
                int y = d.get(wf.weekBasedYear());
                int w = d.get(wf.weekOfWeekBasedYear());
                yield y + "-W" + String.format("%02d", w);
            }
            case "month" -> d.getYear() + "-" + String.format("%02d", d.getMonthValue());
            case "year" -> String.valueOf(d.getYear());
            default -> d.format(DateTimeFormatter.ISO_LOCAL_DATE);
        };
    }

    /** 统计用的内部数据点 */
    private record Point(LocalDateTime time, int times, int amount) {
    }
}
