jest.unmock('../../store');

import * as RNFS from '@dr.pogodin/react-native-fs';

import {modelStore} from '..';
import {downloadManager} from '../../services/downloads';
import {CATALOG_IMAGEGEN} from '../../utils/modelCatalog';
import {AIOS_MODELS_DIR} from '../../utils/paths';

jest.mock('../../utils/deviceCapabilities', () => ({
  ...jest.requireActual('../../utils/deviceCapabilities'),
  getCpuCoreCount: jest.fn().mockResolvedValue(8),
  getRecommendedThreadCount: jest.fn().mockResolvedValue(6),
  checkGpuSupport: jest.fn().mockResolvedValue({isSupported: false}),
  isHighEndDevice: jest.fn().mockResolvedValue(false),
}));

jest.mock('../../api/hf', () => ({
  fetchModelFilesDetails: jest.fn(),
}));

jest.mock('../../services/downloads', () => {
  class MockDownloadCancelledError extends Error {
    modelId: string;
    constructor(modelId: string) {
      super(`Download cancelled for ${modelId}`);
      this.name = 'DownloadCancelledError';
      this.modelId = modelId;
    }
  }
  return {
    DownloadCancelledError: MockDownloadCancelledError,
    downloadManager: {
      isDownloading: jest.fn(),
      startDownload: jest.fn(),
      cancelDownload: jest.fn(),
      setCallbacks: jest.fn(),
      syncWithActiveDownloads: jest.fn().mockResolvedValue(undefined),
      getLastFailedDownloadUrl: jest.fn(),
    },
  };
});

jest.mock('../../utils/androidPermission', () => ({
  ensureStorageAccess: jest.fn().mockResolvedValue(true),
}));

const SD35 = CATALOG_IMAGEGEN.find(m => m.id.startsWith('sd35-medium-q4'))!;
const sd35Path = (name: string) => `${AIOS_MODELS_DIR}/${name}`;

function mockSizes(sizes: Map<string, number>): void {
  (RNFS.stat as jest.Mock).mockImplementation(async (path: string) => {
    const size = sizes.get(path);
    if (size === undefined) {
      throw new Error(`ENOENT: ${path}`);
    }
    return {size};
  });
}

describe('生图套件下载完成判定', () => {
  beforeEach(() => {
    jest.clearAllMocks();
    (RNFS as any).__resetMockState?.();
    (downloadManager.startDownload as jest.Mock).mockResolvedValue(undefined);
    (downloadManager.isDownloading as jest.Mock).mockReturnValue(false);
  });

  it('跳过字节数一致的完整文件，续传半截文件，清理超大文件后重下', async () => {
    const sizes = new Map<string, number>([
      [sd35Path(SD35.file.name), SD35.file.sizeBytes],
      [sd35Path('sd35_clip_l.safetensors'), 1000],
      [sd35Path('sd35_clip_g.safetensors'), SD35.extras![1].sizeBytes + 1],
      [sd35Path('lora_humanpose.safetensors'), SD35.extras![3].sizeBytes],
    ]);
    // sd35_vae.safetensors 不在表内 → stat 抛错 = 缺失
    mockSizes(sizes);

    await modelStore.downloadCatalogEntry(SD35.id, 'modelscope');

    const started = (downloadManager.startDownload as jest.Mock).mock.calls.map(
      call => call[0].filename,
    );
    expect(started).toEqual([
      'sd35_clip_l.safetensors',
      'sd35_clip_g.safetensors',
      'sd35_vae.safetensors',
    ]);
    expect(RNFS.unlink).toHaveBeenCalledWith(
      sd35Path('sd35_clip_g.safetensors'),
    );

    const clipL = (downloadManager.startDownload as jest.Mock).mock.calls.find(
      call => call[0].filename === 'sd35_clip_l.safetensors',
    );
    // 半截文件以原路径交给下载器：原生按本地长度发 Range 续传
    expect(clipL?.[1]).toBe(sd35Path('sd35_clip_l.safetensors'));
    expect(clipL?.[0].downloadUrl).toContain('modelscope.cn');
  });

  it('Try Again 把生图套件失败路由回 downloadCatalogEntry，并沿用失败任务所选源', () => {
    modelStore.models = [];
    const originalDownloadCatalogEntry = modelStore.downloadCatalogEntry;
    const mockDownloadCatalogEntry = jest.fn().mockResolvedValue(undefined);
    modelStore.downloadCatalogEntry = mockDownloadCatalogEntry;
    modelStore.downloadError = {
      code: 'network',
      message: 'stream was reset: CANCEL',
      context: 'download',
      recoverable: true,
      metadata: {
        modelId: `${SD35.id}/sd35_clip_l.safetensors`,
        downloadUrl:
          'https://modelscope.cn/models/city96/stable-diffusion-3.5-medium-gguf/resolve/master/text_encoders/clip_l.safetensors',
      },
    };

    modelStore.retryDownload();

    expect(mockDownloadCatalogEntry).toHaveBeenCalledWith(
      SD35.id,
      'modelscope',
    );
    expect(modelStore.downloadError).toBeNull();
    modelStore.downloadCatalogEntry = originalDownloadCatalogEntry;
  });

  it('重试再次失败时保留失败任务的下载源，供下一次重试继续使用', async () => {
    modelStore.models = [];
    const originalDownloadCatalogEntry = modelStore.downloadCatalogEntry;
    modelStore.downloadCatalogEntry = jest
      .fn()
      .mockRejectedValue(new Error('stream was reset: CANCEL'));
    const downloadUrl =
      'https://modelscope.cn/models/city96/stable-diffusion-3.5-medium-gguf/resolve/master/text_encoders/clip_l.safetensors';
    modelStore.downloadError = {
      code: 'network',
      message: 'stream was reset: CANCEL',
      context: 'download',
      recoverable: true,
      metadata: {
        modelId: `${SD35.id}/sd35_clip_l.safetensors`,
        downloadUrl,
      },
    };

    modelStore.retryDownload();
    await new Promise(resolve => setImmediate(resolve));

    expect(modelStore.downloadError?.metadata?.downloadUrl).toBe(downloadUrl);
    modelStore.downloadCatalogEntry = originalDownloadCatalogEntry;
  });

  it('套件状态只在全部文件字节数一致时才算已下载', async () => {
    const sizes = new Map<string, number>();
    for (const file of [SD35.file, ...(SD35.extras ?? [])]) {
      sizes.set(sd35Path(file.name), file.sizeBytes);
    }
    mockSizes(sizes);

    await modelStore.refreshCatalogImageGenStatus();

    const sd35 = modelStore.catalogImageGenEntries.find(
      entry => entry.entry.id === SD35.id,
    );
    expect(sd35?.isDownloaded).toBe(true);
    const others = modelStore.catalogImageGenEntries.filter(
      entry => entry.entry.id !== SD35.id,
    );
    expect(others.every(entry => !entry.isDownloaded)).toBe(true);

    // 少一个字节 = 半截文件，不得显示已下载
    sizes.set(sd35Path('sd35_vae.safetensors'), SD35.extras![2].sizeBytes - 1);
    await modelStore.refreshCatalogImageGenStatus();

    const sd35After = modelStore.catalogImageGenEntries.find(
      entry => entry.entry.id === SD35.id,
    );
    expect(sd35After?.isDownloaded).toBe(false);
  });
});
