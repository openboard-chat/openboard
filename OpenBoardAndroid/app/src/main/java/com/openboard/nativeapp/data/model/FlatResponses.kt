package com.openboard.nativeapp.data.model

import com.google.gson.annotations.SerializedName

/**
 * 文件/图片上传 API 响应结果模型
 */
data class UploadResponse(
    val status: String? = null,
    val url: String? = null,
    val filename: String? = null,
    @SerializedName("download_url")
    val downloadUrl: String? = null,
    @SerializedName("thumbnail_url")
    val thumbnailUrl: String? = null
)

/**
 * 创建群组 API 响应结果模型
 */
data class CreateGroupResponse(
    val status: String? = null,
    @SerializedName("group_id")
    val groupId: Int = 0
)

/**
 * 拉黑/解黑用户 API 响应结果模型
 */
data class BlockUserResponse(
    val status: String? = null,
    val msg: String? = null,
    @SerializedName("is_blocked")
    val isBlocked: Boolean = false
)

/**
 * 检查软件更新 API 响应结果模型
 *
 * mirror_url 是服务端附带的加速直链兜底：官方 GitHub 直连在部分网络下几乎不可用
 * （实测 14KB/s），客户端把所有镜像前缀方案试完后仍失败时，原样使用该地址。
 * 老服务端不返回这个字段时为 null，不影响原有逻辑。
 */
data class UpdateResponse(
    val status: String? = null,
    val current: String? = null,
    val latest: String? = null,
    @SerializedName("has_update")
    val hasUpdate: Boolean = false,
    @SerializedName("download_url")
    val downloadUrl: String? = null,
    @SerializedName("mirror_url")
    val mirrorUrl: String? = null,
    val url: String? = null,
    val body: String? = null
)
