package com.glowdesk.modules.member.controller;

import com.glowdesk.common.api.ApiResponse;
import com.glowdesk.common.api.PageResult;
import com.glowdesk.common.log.OperLog;
import com.glowdesk.modules.member.dto.AdjustCardRequest;
import com.glowdesk.modules.member.dto.CardRefundRequest;
import com.glowdesk.modules.member.dto.LevelSaveRequest;
import com.glowdesk.modules.member.dto.OpenCardRequest;
import com.glowdesk.modules.member.dto.PointsAdjustRequest;
import com.glowdesk.modules.member.dto.RechargeRequest;
import com.glowdesk.modules.member.entity.MemCardTransaction;
import com.glowdesk.modules.member.entity.MemLevel;
import com.glowdesk.modules.member.entity.MemPointsLog;
import com.glowdesk.modules.member.service.MemberService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "会员管理")
@RestController
@RequestMapping("/api/member")
@RequiredArgsConstructor
public class MemberController {

    private final MemberService memberService;

    // ---------- 会员等级 ----------

    @GetMapping("/levels")
    @PreAuthorize("hasAuthority('member:list')")
    public ApiResponse<List<MemLevel>> levels() {
        return ApiResponse.ok(memberService.levelList());
    }

    @PostMapping("/levels")
    @PreAuthorize("hasAuthority('member:level')")
    @OperLog(module = "会员管理", operation = "新增会员等级")
    public ApiResponse<MemLevel> createLevel(@Valid @RequestBody LevelSaveRequest request) {
        return ApiResponse.ok(memberService.saveLevel(null, request));
    }

    @PutMapping("/levels/{id}")
    @PreAuthorize("hasAuthority('member:level')")
    @OperLog(module = "会员管理", operation = "修改会员等级")
    public ApiResponse<MemLevel> updateLevel(@PathVariable Long id, @Valid @RequestBody LevelSaveRequest request) {
        return ApiResponse.ok(memberService.saveLevel(id, request));
    }

    @DeleteMapping("/levels/{id}")
    @PreAuthorize("hasAuthority('member:level')")
    @OperLog(module = "会员管理", operation = "删除会员等级")
    public ApiResponse<Void> deleteLevel(@PathVariable Long id) {
        memberService.deleteLevel(id);
        return ApiResponse.ok();
    }

    // ---------- 会员卡 ----------

    @GetMapping("/cards")
    @PreAuthorize("hasAuthority('member:list')")
    public ApiResponse<PageResult<Map<String, Object>>> cards(@RequestParam(required = false) Long customerId,
                                                              @RequestParam(required = false) String keyword,
                                                              @RequestParam(required = false) String cardType,
                                                              @RequestParam(required = false) String status,
                                                              @RequestParam(required = false) Long storeId,
                                                              @RequestParam(defaultValue = "1") long page,
                                                              @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(memberService.cardPage(customerId, keyword, cardType, status, storeId, page, size));
    }

    @GetMapping("/cards/{id}")
    @PreAuthorize("hasAuthority('member:list')")
    public ApiResponse<Map<String, Object>> cardDetail(@PathVariable Long id) {
        return ApiResponse.ok(memberService.cardDetail(id));
    }

    @GetMapping("/customers/{customerId}/cards")
    @PreAuthorize("hasAuthority('member:list')")
    public ApiResponse<List<Map<String, Object>>> customerCards(@PathVariable Long customerId) {
        return ApiResponse.ok(memberService.customerCards(customerId));
    }

    @PostMapping("/cards")
    @PreAuthorize("hasAuthority('member:edit')")
    @OperLog(module = "会员管理", operation = "开卡")
    public ApiResponse<Map<String, Object>> openCard(@Valid @RequestBody OpenCardRequest request) {
        return ApiResponse.ok(memberService.openCard(request));
    }

    @PostMapping("/cards/{id}/recharge")
    @PreAuthorize("hasAuthority('member:recharge')")
    @OperLog(module = "会员管理", operation = "会员充值")
    public ApiResponse<Map<String, Object>> recharge(@PathVariable Long id, @Valid @RequestBody RechargeRequest request) {
        request.setCardId(id);
        return ApiResponse.ok(memberService.recharge(request));
    }

    @PostMapping("/cards/{id}/refund")
    @PreAuthorize("hasAuthority('member:refund')")
    @OperLog(module = "会员管理", operation = "会员退卡")
    public ApiResponse<Map<String, Object>> refundCard(@PathVariable Long id, @Valid @RequestBody CardRefundRequest request) {
        return ApiResponse.ok(memberService.refundCard(id, request));
    }

    @PutMapping("/cards/{id}/adjust")
    @PreAuthorize("hasAuthority('member:edit')")
    @OperLog(module = "会员管理", operation = "调整会员卡")
    public ApiResponse<Map<String, Object>> adjustCard(@PathVariable Long id, @Valid @RequestBody AdjustCardRequest request) {
        return ApiResponse.ok(memberService.adjustCard(id, request));
    }

    @GetMapping("/transactions")
    @PreAuthorize("hasAuthority('member:list')")
    public ApiResponse<PageResult<MemCardTransaction>> transactions(@RequestParam(required = false) Long cardId,
                                                                    @RequestParam(required = false) Long customerId,
                                                                    @RequestParam(required = false) String txType,
                                                                    @RequestParam(defaultValue = "1") long page,
                                                                    @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(memberService.transactionPage(cardId, customerId, txType, page, size));
    }

    // ---------- 积分 ----------

    @GetMapping("/points")
    @PreAuthorize("hasAuthority('member:list')")
    public ApiResponse<PageResult<MemPointsLog>> pointsLogs(@RequestParam(required = false) Long customerId,
                                                            @RequestParam(defaultValue = "1") long page,
                                                            @RequestParam(defaultValue = "10") long size) {
        return ApiResponse.ok(memberService.pointsLogPage(customerId, page, size));
    }

    @PostMapping("/customers/{customerId}/points")
    @PreAuthorize("hasAuthority('member:edit')")
    @OperLog(module = "会员管理", operation = "调整客户积分")
    public ApiResponse<MemPointsLog> adjustPoints(@PathVariable Long customerId, @Valid @RequestBody PointsAdjustRequest request) {
        return ApiResponse.ok(memberService.adjustPoints(customerId, request));
    }
}
