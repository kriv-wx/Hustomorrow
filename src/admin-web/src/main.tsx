import { ConfigProvider } from 'antd'
import zhCN from 'antd/locale/zh_CN'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { App } from './App'
import './styles.css'

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <ConfigProvider
      locale={zhCN}
      theme={{
        token: {
          colorPrimary: '#ffd34e',
          colorPrimaryHover: '#ffdf75',
          colorPrimaryActive: '#edaf2e',
          colorPrimaryBg: '#fff1cc',
          colorPrimaryBorder: '#c49038',
          colorPrimaryText: '#77521b',
          colorLink: '#8b500f',
          colorLinkHover: '#693a08',
          colorText: '#2b2114',
          colorTextSecondary: '#665745',
          colorBorder: '#e7d8bc',
          controlOutline: 'rgb(164 104 25 / 18%)',
          borderRadius: 8,
          controlHeight: 38,
          fontFamily: 'Inter, "Microsoft YaHei UI", "PingFang SC", system-ui, sans-serif',
        },
        components: {
          Button: { primaryColor: '#2b2114', primaryShadow: '0 2px 0 rgb(140 82 15 / 12%)' },
          Segmented: { itemSelectedBg: '#ffe7a2', itemSelectedColor: '#2b2114' },
          Table: { headerBg: '#fff7e4', headerColor: '#665745', rowHoverBg: '#fffaf0', borderColor: '#f0e6d4' },
          Drawer: { footerPaddingBlock: 16, footerPaddingInline: 24 },
        },
      }}
    >
      <App />
    </ConfigProvider>
  </StrictMode>,
)
