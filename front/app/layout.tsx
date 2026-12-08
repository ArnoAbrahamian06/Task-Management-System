import type { Metadata, Viewport } from 'next'
import { Inter } from 'next/font/google'
import { ThemeProvider } from '@/components/theme-provider'
import './globals.css'

const inter = Inter({
  subsets: ["latin", "cyrillic"],
  variable: "--font-inter",
  display: 'swap',
});

export const metadata: Metadata = {
  title: 'TaskFlow - Task Management System',
  description: 'Task management system for teams: kanban board, projects, subtasks, notifications.',
}

export const viewport: Viewport = {
  themeColor: '#1a1b2e',
}

export default function RootLayout({
  children,
}: Readonly<{
  children: React.ReactNode
}>) {
  return (
    <html lang="ru" suppressHydrationWarning>
      <body className={`${inter.variable} font-sans antialiased`}>
        <ThemeProvider
          attribute="class"
          defaultTheme="dark"
          enableSystem
          disableTransitionOnChange
          themes={["light", "dark", "midnight", "sunset", "forest", "nord", "cyberpunk"]}
        >
          {children}
        </ThemeProvider>
      </body>
    </html>
  )
}
