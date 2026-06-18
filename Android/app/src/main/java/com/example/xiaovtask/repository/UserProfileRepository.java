package com.example.xiaovtask.repository;

import com.example.xiaovtask.common.AppCallback;
import com.example.xiaovtask.model.UserProfile;

/**
 * 用户档案仓库接口，所有方法均为异步签名。
 */
public interface UserProfileRepository {

    /**
     * 获取用户档案。若未填写过，返回 EMPTY。
     */
    void getProfile(AppCallback<UserProfile> callback);

    /**
     * 保存（创建或更新）用户档案。
     */
    void saveProfile(UserProfile profile, AppCallback<UserProfile> callback);
}
