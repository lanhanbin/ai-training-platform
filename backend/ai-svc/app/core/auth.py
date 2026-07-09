"""认证 & 上下文 — 从 Gateway 传递的 Headers 中提取用户身份

Gateway 在通过 JWT 校验后，将用户信息注入请求 Header:
  - X-User-Id         用户ID
  - X-User-Name       用户名
  - X-User-Real-Name  真实姓名
  - X-User-Role       角色列表（逗号分隔）
  - X-User-Permissions 权限列表（逗号分隔）
  - X-User-Institution 所属机构ID
"""

import logging
from dataclasses import dataclass, field
from typing import List, Optional
from fastapi import Request, HTTPException, Depends

logger = logging.getLogger("ai-svc.auth")


@dataclass
class UserContext:
    """从 Gateway Headers 提取的用户上下文"""
    user_id: int
    username: str
    real_name: str = ""
    roles: List[str] = field(default_factory=list)
    permissions: List[str] = field(default_factory=list)
    institution_id: Optional[int] = None

    def has_role(self, role: str) -> bool:
        return role in self.roles

    def has_any_role(self, *roles: str) -> bool:
        return any(r in self.roles for r in roles)

    def has_permission(self, perm: str) -> bool:
        return perm in self.permissions

    def is_authenticated(self) -> bool:
        return self.user_id > 0


# 匿名用户 Sentinel
ANONYMOUS = UserContext(
    user_id=0,
    username="anonymous",
    real_name="匿名用户",
    roles=[],
    permissions=[],
)


async def get_current_user(request: Request) -> UserContext:
    """从请求 Header 中提取当前用户上下文（FastAPI 依赖注入）"""
    user_id = request.headers.get("X-User-Id", "").strip()
    if not user_id:
        # 开发/调试模式：允许匿名访问
        logger.debug("未检测到 X-User-Id Header，使用匿名用户")
        return ANONYMOUS

    try:
        uid = int(user_id)
    except (ValueError, TypeError):
        logger.warning(f"无效的 X-User-Id: {user_id}")
        return ANONYMOUS

    return UserContext(
        user_id=uid,
        username=request.headers.get("X-User-Name", ""),
        real_name=request.headers.get("X-User-Real-Name", "用户"),
        roles=_split_header(request.headers.get("X-User-Role", "")),
        permissions=_split_header(request.headers.get("X-User-Permissions", "")),
        institution_id=_parse_int_or_none(request.headers.get("X-User-Institution")),
    )


async def require_user(user: UserContext = Depends(get_current_user)) -> UserContext:
    """要求认证用户（非匿名）"""
    if not user.is_authenticated():
        raise HTTPException(status_code=401, detail="未认证，请先登录")
    return user


async def require_role(role: str):
    """要求特定角色 — 返回依赖工厂"""
    async def check(user: UserContext = Depends(get_current_user)) -> UserContext:
        if not user.is_authenticated():
            raise HTTPException(status_code=401, detail="未认证")
        if not user.has_role(role):
            raise HTTPException(status_code=403, detail=f"需要 {role} 角色权限")
        return user
    return check


def _split_header(value: Optional[str]) -> List[str]:
    """解析逗号分隔的 Header 值"""
    if not value:
        return []
    return [v.strip() for v in value.split(",") if v.strip()]


def _parse_int_or_none(value: Optional[str]) -> Optional[int]:
    if not value:
        return None
    try:
        return int(value.strip())
    except (ValueError, TypeError):
        return None
