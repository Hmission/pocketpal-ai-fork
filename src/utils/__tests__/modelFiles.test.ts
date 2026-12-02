import {stat} from '@dr.pogodin/react-native-fs';

import {getLocalFileInfo, getLocalFileState} from '../modelFiles';

describe('getLocalFileState', () => {
  beforeEach(() => {
    (stat as jest.Mock).mockReset();
  });

  it('treats an exact size match as complete', async () => {
    (stat as jest.Mock).mockResolvedValue({size: 1024});

    await expect(getLocalFileState('/models/a.gguf', 1024)).resolves.toBe(
      'complete',
    );
  });

  it('treats a short file as a resumable partial', async () => {
    (stat as jest.Mock).mockResolvedValue({size: 512});

    await expect(getLocalFileState('/models/a.gguf', 1024)).resolves.toBe(
      'partial',
    );
  });

  it('treats an oversized file as corrupt', async () => {
    (stat as jest.Mock).mockResolvedValue({size: 2048});

    await expect(getLocalFileState('/models/a.gguf', 1024)).resolves.toBe(
      'oversized',
    );
  });

  it('treats a stat failure as missing', async () => {
    (stat as jest.Mock).mockRejectedValue(new Error('ENOENT'));

    await expect(getLocalFileState('/models/a.gguf', 1024)).resolves.toBe(
      'missing',
    );
  });

  it('treats an existing file as complete when the expected size is unknown', async () => {
    (stat as jest.Mock).mockResolvedValue({size: 123});

    await expect(getLocalFileInfo('/models/a.gguf', 0)).resolves.toEqual({
      state: 'complete',
      size: 123,
    });
  });
});
