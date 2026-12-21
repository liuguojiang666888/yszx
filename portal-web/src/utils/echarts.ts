import * as echarts from 'echarts'
import type { EChartsOption } from 'echarts'

/**
 * ECharts 最小辅助：init/dispose 封装。
 * TODO: 后续可补充 resize 监听、loading、主题等通用能力。
 */
export function useECharts(container: HTMLElement) {
  const chart = echarts.init(container)

  function setOption(option: EChartsOption) {
    chart.setOption(option)
  }

  function dispose() {
    chart.dispose()
  }

  return { chart, setOption, dispose }
}
