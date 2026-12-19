package com.lighterp.module.miniapp.service;

import com.lighterp.module.miniapp.dto.MiniItemRequest;
import com.lighterp.module.miniapp.dto.MiniSaleOrderRequest;
import com.lighterp.module.miniapp.dto.MiniScanInRequest;
import com.lighterp.module.miniapp.vo.MiniOrderCreatedVO;
import com.lighterp.module.purchase.dto.PurOrderSaveRequest;
import com.lighterp.module.purchase.service.PurOrderService;
import com.lighterp.module.purchase.service.PurReturnService;
import com.lighterp.module.purchase.vo.PurOrderDetailVO;
import com.lighterp.module.sales.dto.SalOrderSaveRequest;
import com.lighterp.module.sales.service.SalOrderService;
import com.lighterp.module.sales.service.SalReturnService;
import com.lighterp.module.sales.vo.SalOrderDetailVO;
import com.lighterp.module.inventory.service.AdjustService;
import com.lighterp.module.inventory.service.CheckService;
import com.lighterp.module.inventory.service.TransferService;
import com.lighterp.common.BizException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * 小程序单据门面：
 * - 扫码入库 → 采购入库单（立即审核）；扫码出库 / 移动开单 → 销售出库单（立即审核）；
 * - 单据详情与作废按分组路由（purchase / purchaseReturn / sales / salesReturn / adjust / check / transfer）。
 * 单据的经办人/业务员由服务层取当前登录用户，总额由服务端重算。
 */
@Service
@RequiredArgsConstructor
public class MiniOrderFacade {

    private final PurOrderService purOrderService;
    private final PurReturnService purReturnService;
    private final SalOrderService salOrderService;
    private final SalReturnService salReturnService;
    private final AdjustService adjustService;
    private final CheckService checkService;
    private final TransferService transferService;

    /**
     * 扫码入库：生成采购入库单并在同一事务内审核入库。
     *
     * @param req 扫码入库请求
     * @return 单据 ID 与单号（CG 开头）
     */
    public MiniOrderCreatedVO scanIn(MiniScanInRequest req) {
        PurOrderSaveRequest save = new PurOrderSaveRequest();
        save.setSupplierId(req.getSupplierId());
        save.setWarehouseId(req.getWarehouseId());
        save.setOrderDate(LocalDate.now());
        save.setRemark(req.getRemark());
        save.setItems(toPurItems(req.getItems()));
        Long id = purOrderService.createAndAuditOrder(save);
        PurOrderDetailVO detail = purOrderService.detail(id);
        return new MiniOrderCreatedVO(id, detail.getOrderNo(), "purchase");
    }

    /**
     * 扫码出库：生成销售出库单并立即审核出库。
     *
     * @param req 扫码出库请求
     * @return 单据 ID 与单号（XS 开头）
     */
    public MiniOrderCreatedVO scanOut(MiniSaleOrderRequest req) {
        return createSaleOrder(req);
    }

    /**
     * 移动开单：与扫码出库相同（生成销售出库单并立即审核）。
     *
     * @param req 移动开单请求
     * @return 单据 ID 与单号（XS 开头）
     */
    public MiniOrderCreatedVO createSaleOrder(MiniSaleOrderRequest req) {
        SalOrderSaveRequest save = new SalOrderSaveRequest();
        save.setCustomerId(req.getCustomerId());
        save.setWarehouseId(req.getWarehouseId());
        save.setOrderDate(LocalDate.now());
        save.setRemark(req.getRemark());
        save.setItems(toSalItems(req.getItems()));
        Long id = salOrderService.createAndAuditOrder(save);
        SalOrderDetailVO detail = salOrderService.detail(id);
        return new MiniOrderCreatedVO(id, detail.getOrderNo(), "sales");
    }

    /**
     * 单据详情：按 group 路由到对应服务详情方法。
     *
     * @param group 单据分组（purchase / purchaseReturn / sales / salesReturn / adjust / check / transfer）
     * @param id    单据 ID
     * @return 各单据详情 VO
     */
    public Object orderDetail(String group, Long id) {
        return switch (normalizeGroup(group)) {
            case "purchase" -> purOrderService.detail(id);
            case "purchasereturn" -> purReturnService.detail(id);
            case "sales" -> salOrderService.detail(id);
            case "salesreturn" -> salReturnService.detail(id);
            case "adjust" -> adjustService.detail(id);
            case "check" -> checkService.detail(id);
            case "transfer" -> transferService.detail(id);
            default -> throw new BizException("未知单据分组");
        };
    }

    /**
     * 单据作废：按 group 路由到对应服务；盘点单不支持作废，固定返回业务错误（400）。
     *
     * @param group 单据分组
     * @param id    单据 ID
     */
    public void voidOrder(String group, Long id) {
        switch (normalizeGroup(group)) {
            case "purchase" -> purOrderService.voidOrder(id);
            case "purchasereturn" -> purReturnService.voidOrder(id);
            case "sales" -> salOrderService.voidOrder(id);
            case "salesreturn" -> salReturnService.voidOrder(id);
            case "adjust" -> adjustService.voidOrder(id);
            case "transfer" -> transferService.voidOrder(id);
            case "check" -> throw new BizException("盘点单不支持作废");
            default -> throw new BizException("未知单据分组");
        }
    }

    /** 分组名归一化：去分隔符转小写，兼容 purchase-return / purchase_return / purchaseReturn */
    public static String normalizeGroup(String group) {
        if (group == null) {
            return "";
        }
        return group.trim().replace("-", "").replace("_", "").toLowerCase();
    }

    private List<PurOrderSaveRequest.Item> toPurItems(List<MiniItemRequest> items) {
        List<PurOrderSaveRequest.Item> list = new ArrayList<>();
        for (MiniItemRequest it : items) {
            PurOrderSaveRequest.Item e = new PurOrderSaveRequest.Item();
            e.setProductId(it.getProductId());
            e.setQty(it.getQty());
            e.setPrice(it.getPrice());
            e.setRemark(it.getRemark());
            list.add(e);
        }
        return list;
    }

    private List<SalOrderSaveRequest.Item> toSalItems(List<MiniItemRequest> items) {
        List<SalOrderSaveRequest.Item> list = new ArrayList<>();
        for (MiniItemRequest it : items) {
            SalOrderSaveRequest.Item e = new SalOrderSaveRequest.Item();
            e.setProductId(it.getProductId());
            e.setQty(it.getQty());
            e.setPrice(it.getPrice());
            e.setRemark(it.getRemark());
            list.add(e);
        }
        return list;
    }
}
