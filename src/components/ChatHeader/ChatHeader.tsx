import React, {useContext} from 'react';
import {Platform, View, TouchableOpacity, Text} from 'react-native';
import {observer} from 'mobx-react';

import {createStyles} from './styles';
import {HeaderRight} from '../HeaderRight';
import {ChatHeaderTitle} from '../ChatHeaderTitle';
import {PhoneIcon} from '../../assets/icons';
import {audioStore} from '../../store/audioStore';
import {
  useSafeAreaFrame,
  useSafeAreaInsets,
} from 'react-native-safe-area-context';
import {getDefaultHeaderHeight} from '@react-navigation/elements';
import {useTheme} from '../../hooks/useTheme';
import {chatSessionStore, modelStore} from '../../store';
import {promptWriter} from '../../services/promptWriter';
import {HeaderLeft} from '../HeaderLeft';
import {
  getModelDisplayName,
  BUTLER_DISPLAY_NAME,
} from '../../utils/modelDisplayNames';
import {L10nContext} from '../../utils';
import {ModelOrigin} from '../../utils/types';

export const ChatHeader: React.FC<{
  onModelPickerPress?: () => void;
  /** PHONE_SPEC §3.1：电话模式入口（点击进入通话 overlay） */
  onPhoneCallPress?: () => void;
}> = observer(({onModelPickerPress, onPhoneCallPress}) => {
  const theme = useTheme();
  const l10n = useContext(L10nContext);

  // PHONE_SPEC §3.1：SenseVoice 未就绪 → 电话入口禁用（半透明示禁用，点击提示引导）
  const phoneReady = audioStore.asrState === 'ready';

  const handlePhonePress = () => {
    if (!phoneReady) {
      // 未就绪：图标禁用态点击不触发入口，由 ChatScreen 统一弹引导
      return;
    }
    onPhoneCallPress?.();
  };

  const insets = useSafeAreaInsets();
  const layout = useSafeAreaFrame();

  // On models with Dynamic Island the status bar height is smaller than the safe area top inset.
  // https://github.com/react-navigation/react-navigation/blob/e4815c538536ddccf4207b87bf3e2f1603dedd84/packages/elements/src/Header/Header.tsx#L52
  // NOTE: in v7, this is fixed and getDefaultHeaderHeight returns the correct height.

  const hasDynamicIsland = Platform.OS === 'ios' && insets.top > 50;
  const statusBarHeight = hasDynamicIsland ? insets.top - 5 : insets.top;

  const headerHeight = getDefaultHeaderHeight(layout, false, statusBarHeight);

  const styles = createStyles({theme, insets, headerHeight});

  const headerStyle = chatSessionStore?.shouldShowHeaderDivider
    ? styles.headerWithDivider
    : styles.headerWithoutDivider;

  const activeModel = modelStore.activeModel;
  // 胶囊三档显示链（B18 §16.1，单点决策）：
  // 已加载聊天模型 → 中文简称；仅管家驻场 → 管家名；均未加载 → 选模型。
  // 引擎就绪信息融入胶囊（SessionStatusBar 引擎项已随整行删除）。
  const modelShort = activeModel
    ? getModelDisplayName(activeModel)
    : promptWriter.isLoaded
      ? BUTLER_DISPLAY_NAME
      : '选模型';
  // 联网（远程服务器）模型：胶囊带归属后缀，提醒对话已离开本机
  const isRemoteModel = activeModel?.origin === ModelOrigin.REMOTE;

  return (
    <View style={styles.wrapper}>
      <View testID="header-view" style={[styles.container, headerStyle]}>
        <View style={styles.leftSection}>
          <HeaderLeft />
          <ChatHeaderTitle />
        </View>
        {/* §18.3：右侧行 gap 6→2，三控件（模型胶囊/新建会话/菜单）收紧为一组 */}
        <View style={styles.rightSection}>
          {/* 模型切换下拉入口：直接出选择器，不跳转模型页
                testID=chat-model-picker-chip：e2e 打开 Pal/模型 Sheet 的唯一定位 */}
          {onModelPickerPress && (
            <TouchableOpacity
              testID="chat-model-picker-chip"
              onPress={onModelPickerPress}
              style={styles.modelPickerChip}>
              <Text
                style={{
                  ...theme.typography.captionS,
                  color: theme.colors.primary,
                }}>
                {modelShort}
                {isRemoteModel ? ` · ${l10n.models.labels.onlineModel}` : ''} ⌄
              </Text>
            </TouchableOpacity>
          )}
          {/* PHONE_SPEC §3.1 + §11.1 / CHAT_UI_SPEC §21 v5.1：电话模式入口（模型胶囊后、菜单前）
              上色口径（2026-09-07 根治，ICON_SPEC §四）：`phone` 是描边型资产，**只传 stroke**。
              旧写法传 fill 会被 svgr 展到 root 上并被无显式 fill 的路径继承 →
              话筒轮廓被填成实心块（大王报障真因；旧注释与 DESIGN_SPEC 旧版「只能传 fill」均为误）。
              触区与 HeaderRight.compactBtn 同族（controlHeight 透明方形）。
              禁用态 = SenseVoice 未就绪（半透明 + 不触发，点击引导在 ChatScreen） */}
          {onPhoneCallPress && (
            <TouchableOpacity
              testID="phone-call-button"
              onPress={handlePhonePress}
              accessibilityLabel="phone call"
              hitSlop={8}
              style={[
                styles.phoneButton,
                !phoneReady && styles.phoneButtonDisabled,
              ]}>
              {/* 尺寸取 m(20)（2026-09-08 装机窗像素定档，销 §157 遗留的 s(16)）：
                  本机的实测——填实修复后，s(16) 下电话描边仅 4px，而同行加号是 6px，
                  电话反而比邻居细 33%（大王报的“粗细一致”未满足）。真因不在尺寸，
                  而在资产级 scale 使有效描边不一致（已按 ICON_SPEC §一第 2 条 v1.2 归一）；
                  归一后同用 m(20) 时两者理论值均为 2.0×(20/24)×3 = 5.0px，与 DESIGN_SPEC
                  触区红线（同行一律 iconSize.m）一致。上一波没一次改完是为了避免
                  “上色 + 尺寸”两个变量互相遮蔽，现在填实已真机确认修好，单变量可改。 */}
              <PhoneIcon
                stroke={
                  phoneReady ? theme.colors.primary : theme.colors.outline
                }
                width={theme.iconSize.m}
                height={theme.iconSize.m}
              />
            </TouchableOpacity>
          )}
          {/* [已裁剪 2026-08] 头部生图入口（CameraIcon imagegen-button）：
                大王裁定收敛至抽屉 drawer-imagegen-button 唯一入口，聊天内生图
                走输入框意图闭环（useChatScheduler）。恢复见 git 历史。 */}
          <HeaderRight />
        </View>
      </View>
      {/* B18 §17 → §18.2：SessionStatusBar 整行删除——引擎就绪融入胶囊（§16.1），
            上下文余量/落盘/召回/情绪 下沉助手卡 AssistantTurnFooter 统一指标行 */}
    </View>
  );
});
