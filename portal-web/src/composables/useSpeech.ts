/**
 * Web Speech API 语音识别封装占位（设计决策 D23）。
 * TODO: 封装 start/stop、识别结果与错误回调；
 * TODO: 浏览器不支持 Web Speech API 时，降级为「模拟识别」并给用户提示。
 */
export interface SpeechRecognizeResult {
  /** 识别文本 */
  transcript: string
  /** 是否为最终结果 */
  isFinal: boolean
}

export function useSpeech() {
  return {
    /** 当前浏览器是否支持 Web Speech API */
    supported: false,
    start(): void {
      // TODO: 初始化 SpeechRecognition 并开始识别
    },
    stop(): void {
      // TODO: 停止识别
    },
  }
}
