package com.yunshu.zhixue.modules.system.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.yunshu.zhixue.modules.system.dto.SystemDtos.SettingsResponse;
import com.yunshu.zhixue.modules.system.dto.SystemDtos.SettingsUpdateRequest;
import com.yunshu.zhixue.modules.system.entity.SystemSetting;
import com.yunshu.zhixue.modules.system.mapper.SystemSettingMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 系统设置（A-T01 ~ A-T03，04 §5.12）：key-value 4 键；
 * 空白字符串统一存 NULL（清空该项）；默认值以代码常量承载（X8）。
 */
@Service
@RequiredArgsConstructor
public class SystemSettingService {

    private final SystemSettingMapper systemSettingMapper;

    /** A-T01 读取（登录即可）；siteName 为空兜底「云枢智学」 */
    public SettingsResponse get() {
        Map<String, String> values = loadValues();
        return toResponse(values);
    }

    /** A-T02 保存 4 项（按 config_key upsert），返回保存后的最新配置 */
    @Transactional
    public SettingsResponse update(SettingsUpdateRequest request) {
        upsert(SystemSetting.KEY_SITE_NAME, request.getSiteName(), "平台名称（浏览器标题与 Logo 旁）");
        upsert(SystemSetting.KEY_SITE_DESCRIPTION, request.getSiteDescription(), "平台描述（多行文本）");
        upsert(SystemSetting.KEY_LOGO_URL, request.getLogoUrl(), "平台 Logo 图片 URL（NULL=未上传，前端隐藏）");
        upsert(SystemSetting.KEY_DEFAULT_AVATAR, request.getDefaultAvatar(), "默认头像 URL（NULL=未设置，前端用默认头像）");
        return get();
    }

    /** A-T03 恢复默认（site_name=云枢智学，其余 NULL），返回重置后的最新配置 */
    @Transactional
    public SettingsResponse reset() {
        upsert(SystemSetting.KEY_SITE_NAME, SystemSetting.DEFAULT_SITE_NAME, "平台名称（浏览器标题与 Logo 旁）");
        upsert(SystemSetting.KEY_SITE_DESCRIPTION, null, "平台描述（多行文本）");
        upsert(SystemSetting.KEY_LOGO_URL, null, "平台 Logo 图片 URL（NULL=未上传，前端隐藏）");
        upsert(SystemSetting.KEY_DEFAULT_AVATAR, null, "默认头像 URL（NULL=未设置，前端用默认头像）");
        return get();
    }

    /** 单键读取（供用户详情头像等场景复用） */
    public String getValue(String key) {
        SystemSetting setting = systemSettingMapper.selectOne(new QueryWrapper<SystemSetting>()
                .eq("config_key", key).last("LIMIT 1"));
        return setting != null ? setting.getConfigValue() : null;
    }

    // —— 私有方法 ——

    private Map<String, String> loadValues() {
        Map<String, String> values = new LinkedHashMap<>();
        for (SystemSetting setting : systemSettingMapper.selectList(new QueryWrapper<SystemSetting>())) {
            values.put(setting.getConfigKey(), setting.getConfigValue());
        }
        return values;
    }

    /** 空白字符串 → NULL（清空该项语义，A-T02） */
    private void upsert(String key, String value, String remark) {
        String normalized = (value == null || value.isBlank()) ? null : value.trim();
        SystemSetting existing = systemSettingMapper.selectOne(new QueryWrapper<SystemSetting>()
                .eq("config_key", key).last("LIMIT 1"));
        if (existing == null) {
            SystemSetting setting = new SystemSetting();
            setting.setConfigKey(key);
            setting.setConfigValue(normalized);
            setting.setRemark(remark);
            systemSettingMapper.insert(setting);
        } else if (!java.util.Objects.equals(existing.getConfigValue(), normalized)) {
            // 显式 set 写 NULL：updateById 的默认策略会忽略 null 字段，无法表达「清空」
            com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<SystemSetting> wrapper =
                    new com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper<>();
            wrapper.eq("id", existing.getId()).set("config_value", normalized);
            systemSettingMapper.update(null, wrapper);
        }
    }

    private SettingsResponse toResponse(Map<String, String> values) {
        String siteName = values.get(SystemSetting.KEY_SITE_NAME);
        return new SettingsResponse(
                (siteName == null || siteName.isBlank()) ? SystemSetting.DEFAULT_SITE_NAME : siteName,
                values.get(SystemSetting.KEY_SITE_DESCRIPTION),
                values.get(SystemSetting.KEY_LOGO_URL),
                values.get(SystemSetting.KEY_DEFAULT_AVATAR));
    }
}
