import { ThemeConfig } from "antd";

export const sanratsTheme: ThemeConfig = {
  token: {
    // Color palette
    colorPrimary: "#1890ff", // Primary brand color
    colorSuccess: "#52c41a",
    colorWarning: "#faad14",
    colorError: "#ff4d4f",
    colorInfo: "#1890ff",

    // Typography
    fontFamily:
      "'Poppins', -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, 'Helvetica Neue', Arial, sans-serif",
    fontSize: 14,
    fontSizeHeading1: 32,
    fontSizeHeading2: 28,
    fontSizeHeading3: 24,
    fontSizeHeading4: 20,
    fontSizeHeading5: 16,

    // Border radius
    borderRadius: 8,
    borderRadiusLG: 12,
    borderRadiusSM: 4,

    // Spacing
    padding: 16,
    paddingLG: 24,
    paddingSM: 12,
    paddingXS: 8,

    // Component specific
    controlHeight: 36,
    controlHeightLG: 44,
    controlHeightSM: 28,

    // Layout
    colorBgContainer: "#ffffff",
    colorBgLayout: "#f5f5f5",
    colorBgElevated: "#ffffff",

    // Line height for better readability with Poppins
    lineHeight: 1.6,
    lineHeightHeading1: 1.2,
    lineHeightHeading2: 1.3,
    lineHeightHeading3: 1.4,

    // Shadows
    boxShadow: "0 2px 8px rgba(0, 0, 0, 0.08)",
    boxShadowSecondary: "0 4px 16px rgba(0, 0, 0, 0.12)",
  },
  components: {
    Button: {
      borderRadius: 8,
      controlHeight: 36,
      fontWeight: 500,
      paddingContentHorizontal: 20,
    },
    Card: {
      borderRadiusLG: 12,
      boxShadowTertiary: "0 2px 8px rgba(0, 0, 0, 0.06)",
      paddingLG: 24,
    },
    Table: {
      borderRadius: 8,
      headerBg: "#fafafa",
      headerColor: "#262626",
      fontWeightStrong: 600,
      cellPaddingBlock: 16,
    },
    Menu: {
      itemBorderRadius: 8,
      itemMarginInline: 8,
      fontSize: 14,
      fontWeight: 500,
    } as any,
    Input: {
      borderRadius: 8,
      controlHeight: 36,
      paddingBlock: 8,
    },
    Select: {
      borderRadius: 8,
      controlHeight: 36,
    },
    Tag: {
      borderRadiusSM: 4,
      fontSizeSM: 12,
      fontWeight: 500,
    } as any,
    Statistic: {
      titleFontSize: 14,
      contentFontSize: 28,
      fontFamily: "'Poppins', sans-serif",
    },
    Layout: {
      headerBg: "#001529",
      headerHeight: 64,
      headerPadding: "0 24px",
      siderBg: "#ffffff",
      bodyBg: "#f5f5f5",
    },
    Badge: {
      fontWeight: 500,
      fontSize: 12,
    } as any,
    Alert: {
      borderRadiusLG: 8,
      fontSizeLG: 14,
    },
  },
};

export const darkTheme: ThemeConfig = {
  ...sanratsTheme,
  token: {
    ...sanratsTheme.token,
    colorBgContainer: "#1f1f1f",
    colorBgLayout: "#141414",
    colorBgElevated: "#262626",
  },
};
