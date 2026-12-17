import printCssUrl from '@/styles/print.css?url'

const PRINT_STYLE_ID = 'startline-print-style'

function ensurePrintStyle() {
  if (document.getElementById(PRINT_STYLE_ID)) {
    return Promise.resolve()
  }

  return new Promise((resolve) => {
    const link = document.createElement('link')
    link.id = PRINT_STYLE_ID
    link.rel = 'stylesheet'
    link.href = printCssUrl
    link.onload = () => resolve()
    link.onerror = () => resolve()
    document.head.appendChild(link)
  })
}

export async function printPage() {
  await ensurePrintStyle()
  window.print()
}
