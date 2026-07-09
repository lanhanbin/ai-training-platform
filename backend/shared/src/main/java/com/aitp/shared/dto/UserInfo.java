package com.aitp.shared.dto;

import com.aitp.shared.constant.RoleConstant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserInfo {

    private String id;
    private String username;
    private String realName;

    /** 后端大写角色 */
    private String role;

    /** 前端小写角色 */
    private String roleFrontend;

    private String email;
    private String phone;
    private String avatarUrl;
    private String institutionId;
    private String studentNo;
    private String teacherNo;
    private String className;
    private List<String> permissions;

    /** 构建时自动转换前后端角色 */
    public String getRoleFrontend() {
        if (roleFrontend != null) return roleFrontend;
        return RoleConstant.toFrontend(role);
    }
}
