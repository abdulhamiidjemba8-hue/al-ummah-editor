import type { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'com.alummah.editor',
  appName: 'Al Ummah Editor',
  webDir: 'www',
  backgroundColor: '#0B6E4F',
  android: {
    allowMixedContent: true
  },
  server: {
    androidScheme: 'https'
  }
};

export default config;
