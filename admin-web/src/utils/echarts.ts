import * as echarts from 'echarts'

/** ECharts 实例类型（由 init 推导，避免依赖内部类型导出） */
export type EChartsInstance = ReturnType<typeof echarts.init>

export interface UseEChartsResult {
  chart: EChartsInstance
  /** 释放实例（组件卸载时调用） */
  dispose: () => void
}

/**
 * useECharts 最小辅助：init / dispose 封装。
 * 调用方负责 setOption 与 resize 监听（骨架阶段不内置）。
 */
export function useECharts(el: HTMLElement, theme?: string): UseEChartsResult {
  const chart = echarts.init(el, theme)

  const dispose = () => {
    chart.dispose()
  }

  return { chart, dispose }
}
