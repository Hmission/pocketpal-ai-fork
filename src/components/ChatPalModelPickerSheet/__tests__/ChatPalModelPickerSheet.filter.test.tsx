import React from 'react';
import {Keyboard} from 'react-native';

import {render as baseRender, within} from '../../../../jest/test-utils';
import {createModel} from '../../../../jest/fixtures/models';
import {ModelOrigin, ModelType} from '../../../utils/types';
import {l10n} from '../../../locales';

import {ChatPalModelPickerSheet} from '../ChatPalModelPickerSheet';
import {modelStore} from '../../../store';

// Keyboard.addListener 在测试环境需返回带 remove 的订阅对象
jest.spyOn(Keyboard, 'addListener').mockReturnValue({remove: jest.fn()} as any);

const render = (ui: React.ReactElement) =>
  baseRender(ui, {withBottomSheetProvider: true});

// 中文简称注册表命中模型（Qwen3.5-4B → 通义千问 4B）
const llmModel = createModel({
  id: 'llm-qwen',
  name: 'Qwen3.5-4B-Uncensored-Q4_K_M',
  isDownloaded: true,
  modelType: ModelType.LLM,
});

// 非 LLM（projection 嵌入模型）：聊天链路不可加载，弹窗必须不显示
const projectionModel = createModel({
  id: 'proj-qwen',
  name: 'Qwen3.5-mmproj-f16',
  isDownloaded: true,
  modelType: ModelType.PROJECTION,
});

// 生图模型（manifest 声明文件）：即使标 LLM 也必须在聊天选择中屏蔽
const imageGenModel = createModel({
  id: 'img-sd35',
  name: 'sd35_medium_q4_k_m.gguf',
  filename: 'sd35_medium_q4_k_m.gguf',
  isDownloaded: true,
  modelType: ModelType.LLM,
});

// 联网（远程）模型：来自远端服务器（百炼等），卡面需带归属徽章
const remoteModel = createModel({
  id: 'remote-qwen38',
  name: 'qwen3.8-flash',
  isDownloaded: true,
  modelType: ModelType.LLM,
  origin: ModelOrigin.REMOTE,
});

describe('ChatPalModelPickerSheet LLM 过滤与中文简称（冒烟）', () => {
  beforeEach(() => {
    (modelStore as any).models = [llmModel, projectionModel, imageGenModel];
    (modelStore as any).activeModelId = undefined;
  });

  it('仅显示 LLM 模型：projection 嵌入模型被过滤', () => {
    const {queryByText} = render(
      <ChatPalModelPickerSheet
        isVisible
        chatInputHeight={0}
        onClose={jest.fn()}
      />,
    );
    expect(queryByText('Qwen3.5-mmproj-f16')).toBeNull();
  });

  it('生图模型（manifest 声明文件）在聊天选择中屏蔽', () => {
    const {queryByText} = render(
      <ChatPalModelPickerSheet
        isVisible
        chatInputHeight={0}
        onClose={jest.fn()}
      />,
    );
    expect(queryByText('sd35_medium_q4_k_m.gguf')).toBeNull();
  });

  it('命中注册表的 LLM 显示中文简称+参数标签，不显示原文件名', () => {
    const {getByText, queryByText} = render(
      <ChatPalModelPickerSheet
        isVisible
        chatInputHeight={0}
        onClose={jest.fn()}
      />,
    );
    // 新条目格式：中文简称（参数量_量化档）
    expect(getByText('通义千问 4B（4B_Q4）')).toBeTruthy();
    // 原始文件名不再展示
    expect(queryByText('Qwen3.5-4B-Uncensored-Q4_K_M')).toBeNull();
  });

  it('联网（远程）模型卡显示「联网」归属徽章，本地模型卡不显示', () => {
    (modelStore as any).models = [llmModel, remoteModel];
    const {getByTestId} = render(
      <ChatPalModelPickerSheet
        isVisible
        chatInputHeight={0}
        onClose={jest.fn()}
      />,
    );
    const onlineLabel = l10n.en.models.labels.onlineModel;
    expect(
      within(getByTestId('picker-card-remote-qwen38')).getByText(onlineLabel),
    ).toBeTruthy();
    expect(
      within(getByTestId('picker-card-llm-qwen')).queryByText(onlineLabel),
    ).toBeNull();
  });
});
