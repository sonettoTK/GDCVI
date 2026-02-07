#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
GitHub加速 - 更新hosts文件脚本
需要以管理员身份运行此脚本
"""

import os
import sys
import ctypes
import urllib.request
import subprocess
from pathlib import Path

HOSTS_PATH = r"C:\Windows\System32\drivers\etc\hosts"
GITHUB520_URL = "https://raw.hellogithub.com/hosts"
BACKUP_PATH = Path(__file__).parent / "hosts.backup"

# 内置的GitHub520 hosts配置（如果下载失败时使用）
FALLBACK_HOSTS = """# GitHub520 Host Start
140.82.112.25                 alive.github.com
20.205.243.168                api.github.com
140.82.114.22                 api.individual.githubcopilot.com
185.199.110.133               avatars.githubusercontent.com
185.199.110.133               avatars0.githubusercontent.com
185.199.110.133               avatars1.githubusercontent.com
185.199.110.133               avatars2.githubusercontent.com
185.199.110.133               avatars3.githubusercontent.com
185.199.110.133               avatars4.githubusercontent.com
185.199.110.133               avatars5.githubusercontent.com
185.199.110.133               camo.githubusercontent.com
140.82.113.21                 central.github.com
185.199.110.133               cloud.githubusercontent.com
20.205.243.165                codeload.github.com
140.82.112.21                 collector.github.com
185.199.110.133               desktop.githubusercontent.com
185.199.110.133               favicons.githubusercontent.com
20.205.243.166                gist.github.com
54.231.226.233                github-cloud.s3.amazonaws.com
16.182.36.105                 github-com.s3.amazonaws.com
16.15.183.215                 github-production-release-asset-2e65be.s3.amazonaws.com
52.217.225.41                 github-production-repository-file-5c1aeb.s3.amazonaws.com
3.5.28.61                     github-production-user-asset-6210df.s3.amazonaws.com
192.0.66.2                    github.blog
20.205.243.166                github.com
140.82.112.17                 github.community
185.199.109.154               github.githubassets.com
151.101.129.194               github.global.ssl.fastly.net
185.199.111.153               github.io
185.199.110.133               github.map.fastly.net
185.199.111.153               githubstatus.com
140.82.112.25                 live.github.com
185.199.110.133               media.githubusercontent.com
185.199.110.133               objects.githubusercontent.com
13.107.42.16                  pipelines.actions.githubusercontent.com
185.199.110.133               raw.githubusercontent.com
185.199.110.133               user-images.githubusercontent.com
13.107.213.73                 vscode.dev
140.82.114.21                 education.github.com
185.199.110.133               private-user-images.githubusercontent.com
# GitHub520 Host End
"""


def is_admin():
    """检查是否有管理员权限"""
    try:
        return ctypes.windll.shell32.IsUserAnAdmin()
    except:
        return False


def print_color(text, color=None):
    """打印带颜色的文本"""
    colors = {
        'red': 31,
        'green': 32,
        'yellow': 33,
        'blue': 34,
        'cyan': 36,
        'gray': 90
    }
    if color in colors:
        print(f"\033[{colors[color]}m{text}\033[0m")
    else:
        print(text)


def download_github520_hosts():
    """下载GitHub520的hosts配置"""
    print_color("正在下载GitHub520 hosts配置...", "cyan")
    try:
        req = urllib.request.Request(
            GITHUB520_URL,
            headers={'User-Agent': 'Mozilla/5.0'}
        )
        with urllib.request.urlopen(req, timeout=30) as response:
            return response.read().decode('utf-8')
    except Exception as e:
        print_color(f"下载失败：{e}", "yellow")
        print_color("使用内置hosts配置...", "yellow")
        return FALLBACK_HOSTS


def update_hosts_file(github520_hosts):
    """更新hosts文件"""
    print_color("正在读取当前hosts文件...", "cyan")

    try:
        with open(HOSTS_PATH, 'r', encoding='utf-8') as f:
            hosts_content = f.read()
    except UnicodeDecodeError:
        # 如果UTF-8失败，尝试其他编码
        with open(HOSTS_PATH, 'r', encoding='gbk') as f:
            hosts_content = f.read()

    # 检查是否已存在GitHub520配置
    if "# GitHub520 Host Start" in hosts_content:
        print_color("检测到已存在GitHub520配置，正在更新...", "cyan")
        # 删除旧的配置
        import re
        hosts_content = re.sub(
            r'# GitHub520 Host Start.*?# GitHub520 Host End',
            '',
            hosts_content,
            flags=re.DOTALL
        )
        hosts_content = hosts_content.strip()
    else:
        print_color("未检测到GitHub520配置，正在添加...", "cyan")

    # 添加新配置
    new_content = hosts_content + "\n\n" + github520_hosts

    # 备份原文件
    print_color("正在备份原hosts文件...", "cyan")
    try:
        with open(BACKUP_PATH, 'w', encoding='utf-8') as f:
            f.write(hosts_content)
        print_color(f"备份已保存到：{BACKUP_PATH}", "green")
    except Exception as e:
        print_color(f"备份失败：{e}", "yellow")

    # 保存新文件
    print_color("正在保存hosts文件...", "cyan")
    try:
        with open(HOSTS_PATH, 'w', encoding='utf-8') as f:
            f.write(new_content)
        print_color("hosts文件更新成功！", "green")
        return True
    except Exception as e:
        print_color(f"保存失败：{e}", "red")
        return False


def flush_dns():
    """刷新DNS缓存"""
    print_color("正在刷新DNS缓存...", "cyan")
    try:
        subprocess.run(['ipconfig', '/flushdns'],
                      capture_output=True,
                      text=True,
                      check=True)
        print_color("DNS缓存刷新成功！", "green")
    except Exception as e:
        print_color(f"DNS缓存刷新失败：{e}", "yellow")
        print_color("但hosts文件已更新，可以尝试重启浏览器或电脑。", "yellow")


def main():
    """主函数"""
    print_color("\n========================================", "green")
    print_color("GitHub加速配置工具", "green")
    print_color("========================================\n", "green")

    # 检查管理员权限
    if not is_admin():
        print_color("错误：需要管理员权限运行此脚本！", "red")
        print_color("\n请按以下步骤操作：", "yellow")
        print_color("1. 右键点击此文件", "yellow")
        print_color("2. 选择'以管理员身份运行'", "yellow")
        input("\n按任意键退出...")
        sys.exit(1)

    # 下载GitHub520配置
    github520_hosts = download_github520_hosts()

    # 更新hosts文件
    if not update_hosts_file(github520_hosts):
        input("\n按任意键退出...")
        sys.exit(1)

    # 刷新DNS
    flush_dns()

    print_color("\n========================================", "green")
    print_color("GitHub加速配置完成！", "green")
    print_color("========================================\n", "green")
    print_color("现在可以访问GitHub了：https://github.com", "cyan")
    print_color("\n提示：如果访问仍然缓慢，请尝试：", "yellow")
    print_color("1. 重启浏览器", "yellow")
    print_color("2. 或重启电脑", "yellow")
    print_color("\n按任意键退出...", "gray")
    input()


if __name__ == "__main__":
    main()