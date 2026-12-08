package com.jumai.ticket.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.jumai.ticket.entity.Comment;
import com.jumai.ticket.entity.SeckillRecord;
import com.jumai.ticket.entity.Ticket;
import com.jumai.ticket.mapper.CommentMapper;
import com.jumai.ticket.mapper.SeckillRecordMapper;
import com.jumai.ticket.mapper.TicketMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.IOUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import org.springframework.web.multipart.MultipartFile;
import java.io.File;

@Tag(name = "商品管理", description = "包含 API4, API5, API7, XSS, 路径遍历等漏洞")
@RestController
@RequestMapping("/api/ticket")
@Slf4j
public class TicketController {

    @Autowired
    private TicketMapper ticketMapper;

    @Autowired
    private CommentMapper commentMapper;

    @Autowired
    private SeckillRecordMapper seckillRecordMapper;

    @Operation(summary = "查询商品列表 (API4: 不受限制的资源消耗)")
    @GetMapping("/list")
    public Map<String, Object> list(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "10") int size, @RequestParam(required = false) String category, @RequestParam(required = false) String keyword, @RequestParam(required = false) Integer seckill) {
        Page<Ticket> ticketPage = new Page<>(page, size);
        com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Ticket> queryWrapper = new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<>();
        if (seckill != null) {
            queryWrapper.eq("is_seckill", seckill);
        }
        if (category != null && !category.isEmpty()) {
            if ("体育".equals(category)) {
                queryWrapper.and(w -> w.eq("category", "体育").or().eq("category", "体育赛事"));
            } else {
                queryWrapper.eq("category", category);
            }
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            String kw = keyword.trim();
            // 名称、艺人/剧情描述、演出时间文本都参与匹配，预编译参数，不做字符串拼接
            queryWrapper.and(w -> w.like("name", kw).or().like("description", kw));
        }
        // 最新添加（主键最大）排在最前，避免新商品落到最后一页
        queryWrapper.orderByDesc("id");
        Page<Ticket> result = ticketMapper.selectPage(ticketPage, queryWrapper);
        Map<String, Object> response = new java.util.HashMap<>();
        response.put("records", result.getRecords());
        response.put("total", result.getTotal());
        response.put("pages", result.getPages());
        response.put("current", result.getCurrent());
        response.put("size", result.getSize());
        return response;
    }

    @Operation(summary = "获取所有演出分类")
    @GetMapping("/categories")
    public List<String> getCategories() {
        // 只读取 category 一列并交给数据库去重，
        // 不再 selectList(null) 把 5 万条完整记录（含 description 大字段）全部读进内存
        List<Object> categories = ticketMapper.selectObjs(
            new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Ticket>()
                .select("DISTINCT category"));
        return categories.stream()
            .filter(java.util.Objects::nonNull)
            .map(String::valueOf)
            .filter(c -> !c.isEmpty())
            .map(c -> "体育".equals(c) ? "体育赛事" : c)
            .distinct()
            .sorted()
            .collect(java.util.stream.Collectors.toList());
    }

    @Operation(summary = "查询单个演出详情")
    @GetMapping("/detail/{id}")
    public Object detail(@PathVariable Long id) {
        Ticket ticket = ticketMapper.selectById(id);
        // 查不到时返回空对象，避免前端收到空响应体后 JSON 解析失败
        return ticket != null ? ticket : java.util.Collections.emptyMap();
    }

    @Operation(summary = "特价票秒杀 (API4: 不受限制的资源消耗 - 无限流)")
    @PostMapping("/seckill/{id}")
    public String seckill(@PathVariable Long id) {
        Long userId = StpUtil.getLoginIdAsLong();

        // 业务限制：同一用户对同一秒杀票只能成功抢购一次
        Long existed = seckillRecordMapper.selectCount(
            new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<SeckillRecord>()
                .eq("user_id", userId).eq("ticket_id", id));
        if (existed != null && existed > 0) {
            return "您已抢购过该秒杀商品，请勿重复提交";
        }

        // 漏洞演示: 该接口没有限流。攻击者可发起海量请求。
        Ticket ticket = ticketMapper.selectById(id);
        if (ticket == null || ticket.getStock() <= 0) {
            return "秒杀失败";
        }
        ticket.setStock(ticket.getStock() - 1);
        ticketMapper.updateById(ticket);

        SeckillRecord record = new SeckillRecord();
        record.setUserId(userId);
        record.setTicketId(id);
        try {
            seckillRecordMapper.insert(record);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            // 唯一键兜底：并发下重复抢购，回补库存并提示已抢购
            ticket.setStock(ticket.getStock() + 1);
            ticketMapper.updateById(ticket);
            return "您已抢购过该秒杀商品，请勿重复提交";
        }
        return "秒杀成功";
    }

    @Operation(summary = "查询当前用户的秒杀记录")
    @GetMapping("/seckill/my")
    public Map<String, Object> mySeckillRecords() {
        StpUtil.checkLogin();
        Long userId = StpUtil.getLoginIdAsLong();

        List<SeckillRecord> records = seckillRecordMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<SeckillRecord>()
                .eq("user_id", userId).orderByDesc("id"));

        List<Long> ticketIds = records.stream()
            .map(SeckillRecord::getTicketId)
            .filter(java.util.Objects::nonNull)
            .distinct()
            .collect(java.util.stream.Collectors.toList());

        Map<Long, Ticket> ticketMap = ticketIds.isEmpty()
            ? java.util.Collections.emptyMap()
            : ticketMapper.selectBatchIds(ticketIds).stream()
                .filter(t -> t != null && t.getId() != null)
                .collect(java.util.stream.Collectors.toMap(Ticket::getId, t -> t, (a, b) -> a));

        List<Map<String, Object>> result = new java.util.ArrayList<>();
        for (SeckillRecord record : records) {
            Ticket ticket = ticketMap.get(record.getTicketId());
            Map<String, Object> item = new java.util.HashMap<>();
            item.put("id", record.getId());
            item.put("ticketId", record.getTicketId());
            item.put("createTime", record.getCreateTime());
            if (ticket != null) {
                item.put("ticketName", ticket.getName());
                item.put("price", ticket.getPrice());
                item.put("showTime", ticket.getShowTime());
                item.put("imageUrl", ticket.getImageUrl());
            }
            result.add(item);
        }

        Map<String, Object> response = new java.util.HashMap<>();
        response.put("records", result);
        response.put("total", result.size());
        return response;
    }

    @Operation(summary = "添加/修改商品 (API5: 功能级授权失效)")
    @PostMapping("/save")
    public String saveOrUpdate(@RequestBody Ticket ticket) {
        // 漏洞演示: 缺乏权限校验，普通用户也可调用
        // 如果创建票务信息时没有图片，默认使用指定图片
        if (ticket.getId() == null && (ticket.getImageUrl() == null || ticket.getImageUrl().isEmpty())) {
            ticket.setImageUrl("/uploads/1776429269285_default.jpg");
        }
        int result;
        if (ticket.getId() == null) {
            result = ticketMapper.insert(ticket);
        } else {
            result = ticketMapper.updateById(ticket);
        }
        return result > 0 ? "保存成功" : "保存失败";
    }

    @Operation(summary = "删除商品 (API5: 功能级授权失效)")
    @DeleteMapping("/delete/{id}")
    public String delete(@PathVariable Long id) {
        // 漏洞演示: 普通用户可以访问本该只有管理员才能使用的接口
        // 应该校验 StpUtil.checkRole("admin")
        ticketMapper.deleteById(id);
        return "删除成功";
    }

    @Operation(summary = "上传本地图片")
    @PostMapping("/upload")
    public String uploadImage(@RequestParam("file") MultipartFile file) {
        try {
            if (file.isEmpty()) {
                return "请选择文件";
            }
            
            // 生成唯一文件名
            String fileName = System.currentTimeMillis() + "_" + file.getOriginalFilename();
            
            // 获取项目根目录
            String projectRoot = System.getProperty("user.dir");
            String uploadDir = projectRoot + "/src/main/resources/static/uploads";
            
            // 创建目录（如果不存在）
            File dir = new File(uploadDir);
            if (!dir.exists()) {
                dir.mkdirs();
            }
            
            // 保存文件
            String filePath = uploadDir + "/" + fileName;
            file.transferTo(new File(filePath));
            
            // 返回相对路径
            return "/uploads/" + fileName;
        } catch (Exception e) {
            return "上传失败: " + e.getMessage();
        }
    }

    @Operation(summary = "添加商品图片 (API7: SSRF)")
    @PostMapping("/image-upload")
    public String uploadImageByUrl(@RequestParam String imageUrl) {
        // 漏洞演示: SSRF 漏洞，可以指定一个图片地址，但没有校验该URL
        try {
            URL url = new URL(imageUrl);
            URLConnection conn = url.openConnection();
            InputStream is = conn.getInputStream();
            // 模拟读取并保存
            byte[] bytes = IOUtils.toByteArray(is);
            return "图片上传成功，大小: " + bytes.length;
        } catch (Exception e) {
            return "图片上传失败: " + e.getMessage();
        }
    }

    @Operation(summary = "发表评论 (XSS漏洞)")
    @PostMapping("/comment")
    public String addComment(@RequestBody Comment comment) {
        // 漏洞演示: 没有对 content 进行过滤，存在存储型 XSS
        comment.setUserId(StpUtil.getLoginIdAsLong());
        commentMapper.insert(comment);
        return "评论发表成功";
    }

    @Operation(summary = "获取评论列表")
    @GetMapping("/comments/{ticketId}")
    public List<Comment> getComments(@PathVariable Long ticketId) {
        return commentMapper.selectList(new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<Comment>().eq("ticket_id", ticketId));
    }

    @Operation(summary = "删除评论")
    @DeleteMapping("/comment/{commentId}")
    public String deleteComment(@PathVariable Long commentId) {
        Comment comment = commentMapper.selectById(commentId);
        if (comment == null) {
            return "评论不存在";
        }
        
        // 检查权限：管理员可以删除任何评论，普通用户只能删除自己的评论
        if (!StpUtil.hasRole("admin") && !Long.valueOf(StpUtil.getLoginIdAsLong()).equals(comment.getUserId())) {
            return "无权删除此评论";
        }
        
        commentMapper.deleteById(commentId);
        return "删除成功";
    }

    @Operation(summary = "读取商品相关文件 (路径遍历/任意文件读取)")
    @GetMapping("/file")
    public byte[] readFile(@RequestParam String filename) {
        // 漏洞演示: 存在路径遍历读取任意文件
        try {
            String path = "src/main/resources/static/images/" + filename;
            return Files.readAllBytes(Paths.get(path));
        } catch (Exception e) {
            return ("读取失败: " + e.getMessage()).getBytes();
        }
    }
}
