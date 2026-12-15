export class LatestRequest {
  private current = 0;

  async run<T>(load: () => Promise<T>, apply: (result: T) => void, fail: (error: unknown) => void): Promise<void> {
    const request = ++this.current;
    try {
      const result = await load();
      if (request === this.current) {
        apply(result);
      }
    } catch (error) {
      if (request === this.current) {
        fail(error);
      }
    }
  }
}
