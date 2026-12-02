/**
 * modelFiles — 本地模型文件完成态判定（单一口径）
 *
 * 完成 = 存在且字节数与 catalog 清单严格一致。只查「存在」会把断流后的半截
 * 文件误判为已下载（2026-12-02 断流修复根因之一）；下载预扫描与套件状态刷新
 * 共用本判定，防止两处口径漂移。
 */
import * as RNFS from '@dr.pogodin/react-native-fs';

export type LocalFileState = 'complete' | 'partial' | 'oversized' | 'missing';

export interface LocalFileInfo {
  state: LocalFileState;
  size: number;
}

export async function getLocalFileInfo(
  path: string,
  expectedBytes: number,
): Promise<LocalFileInfo> {
  try {
    const info = await RNFS.stat(path);
    const size = Number(info?.size ?? 0);
    if (expectedBytes <= 0) {
      // 期望值未知：无法核验，按完整处理（catalog 调用不会走到这里）
      return {state: 'complete', size};
    }
    const state: LocalFileState =
      size === expectedBytes
        ? 'complete'
        : size < expectedBytes
          ? 'partial'
          : 'oversized';
    return {state, size};
  } catch {
    return {state: 'missing', size: 0};
  }
}

export async function getLocalFileState(
  path: string,
  expectedBytes: number,
): Promise<LocalFileState> {
  return (await getLocalFileInfo(path, expectedBytes)).state;
}
