package com.personal.studytracker;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

final class Curriculum {
    static final int VERSION = 5;
    static final int ADDITIONS_VERSION = 3;

    static final class Definition {
        final String name;
        final String guidance;
        final List<String> items;

        Definition(String name, String guidance, String... items) {
            this.name = name;
            this.guidance = guidance;
            this.items = Collections.unmodifiableList(Arrays.asList(items));
        }
    }

    static final class Addition {
        final String topic;
        final String text;

        Addition(String topic, String text) {
            this.topic = topic;
            this.text = text;
        }
    }

    private Curriculum() {}

    static List<Addition> additions() {
        List<Addition> additions = new ArrayList<>();
        additions(additions, "Networking",
                "What is a network",
                "MAC addresses and Ethernet frames",
                "ICMP",
                "TLS and certificates",
                "Network scanning with Nmap (own lab)",
                "Packet sniffing basics",
                "Common network attacks and defences",
                "Hands-on networking lab (Packet Tracer or VirtualBox)",
                "IPv6 in more depth",
                "VLANs and trunking",
                "Spanning Tree Protocol",
                "Port security",
                "Network segmentation and DMZs",
                "IDS and IPS",
                "SNMP and syslog",
                "NTP",
                "ARP spoofing, DNS poisoning, and man-in-the-middle risks");
        addPowerShellAdditions(additions);
        additions(additions, "Linux",
                "sudoers file",
                "PAM and password policies",
                "Authentication logs",
                "ufw and iptables",
                "auditd",
                "Secure kernel and system updates",
                "File integrity checking with AIDE",
                "lsof",
                "Rootkit-checking tools (chkrootkit, rkhunter)");
        additions(additions, "Scripting",
                "Bash command-line arguments ($1, $2, and positional parameters)",
                "Python virtual environments and pip",
                "Parsing JSON in Python",
                "Script logging",
                "Lab-only Python port scanner",
                "Unit testing basics",
                "Safe secrets handling with environment variables",
                "Git branching and merging",
                "Code review and linting");
        additions(additions, "OS (Windows-focused)",
                "Sysinternals tools (Process Explorer, Autoruns)",
                "Windows Update and patching",
                "BitLocker",
                "Logon event auditing and event IDs",
                "Credential Manager",
                "Windows Firewall with Advanced Security",
                "Local administrator protection and least privilege",
                "Windows service security and weak permissions",
                "AppLocker and Windows Defender Application Control");
        additions(additions, "Cloud",
                "Encryption and key management",
                "Serverless computing",
                "Infrastructure as code with Terraform",
                "Kubernetes basics",
                "Cloud storage security",
                "Cloud backup and disaster recovery",
                "MFA and single sign-on",
                "Cost monitoring and billing alerts",
                "Compliance and data residency");
        additions(additions, "CTFs",
                "Linux privilege escalation basics",
                "Wireshark traffic analysis",
                "Password-cracking concepts (John the Ripper)",
                "SQL injection and cross-site scripting challenges",
                "Encoding and hashing basics (Base64, hexadecimal)",
                "File carving and metadata analysis",
                "Memory forensics with Volatility",
                "Windows privilege escalation basics",
                "Personal CTF workflow");
        additions(additions, "Labs",
                "Centralized logging lab with Wazuh",
                "Event log forwarding",
                "Attack-and-detect exercise in an isolated lab",
                "DVWA web application lab",
                "pfSense and Suricata lab",
                "Credential security lab",
                "Vulnerability scanning lab with OpenVAS",
                "Network diagram and asset inventory",
                "Lab rebuild routine");
        additions(additions, "Cybersecurity Frameworks",
                "CIA triad",
                "Diamond Model",
                "MITRE D3FEND",
                "NIST incident response lifecycle",
                "OWASP ASVS and testing guide",
                "GDPR and privacy laws",
                "Cloud Controls Matrix",
                "SOC 2",
                "Attack mapping exercise");
        return Collections.unmodifiableList(additions);
    }

    private static void addPowerShellAdditions(List<Addition> additions) {
        additions(additions, "PowerShell",
                "PowerShell: splatting",
                "PowerShell: pipeline-aware parameters (ValueFromPipeline)",
                "PowerShell: the -match operator",
                "PowerShell: Group-Object and Measure-Object",
                "PowerShell: calculated properties with Select-Object",
                "PowerShell: background jobs",
                "PowerShell: the Registry as a PowerShell drive",
                "PowerShell: Active Directory cmdlets (Get-ADUser and related commands)",
                "PowerShell: Pester testing");
    }

    private static void additions(
            List<Addition> additions, String topic, String... texts) {
        for (String text : texts) additions.add(new Addition(topic, text));
    }

    static List<Definition> all() {
        List<Definition> topics = new ArrayList<>();
        topics.add(new Definition("Linux",
                "You already know basics — push into logs, systemd, and permission edge cases.",
                "File system hierarchy (FHS)",
                "Permissions & ownership (rwx, chmod, chown, umask)",
                "SUID/SGID/sticky bit", "ACLs (getfacl/setfacl)", "Users & groups management",
                "systemd & services (systemctl, journalctl)",
                "Process management (ps, top/htop, kill, nice)",
                "Package management (apt/yum/dnf/pacman)", "Log files (/var/log, syslog, auth.log)",
                "Shell basics (variables, loops, conditionals)",
                "Networking commands (ip, ss, netstat, iptables/nftables)",
                "Cron jobs & scheduled tasks", "Disk management (fdisk, mount, df, du)",
                "SSH configuration & key-based auth", "Environment variables & PATH",
                "Text processing (grep, sed, awk, cut, find)", "Bash history & aliases",
                "Archiving & compression (tar, gzip)",
                "Security hardening basics (fail2ban, SELinux/AppArmor)"));
        topics.add(new Definition("Networking",
                "Move to timed subnetting drills next — the models are solid.",
                "OSI model (7 layers)", "TCP/IP model", "IP addressing (IPv4, IPv6 basics)",
                "Subnetting & CIDR", "DNS (records, resolution process)", "DHCP", "ARP",
                "TCP vs UDP", "Three-way handshake",
                "Common ports & protocols (HTTP/HTTPS, FTP, SSH, SMTP)",
                "Routing basics (static/dynamic)", "Switching basics (VLANs, STP)", "NAT & PAT",
                "Firewalls & ACLs", "VPNs & tunneling",
                "Wireless networking basics (WPA2/3)",
                "Troubleshooting tools (ping, traceroute, nslookup, Wireshark)",
                "Proxy servers", "Load balancers"));
        topics.add(new Definition("Scripting",
                "Bash first, pairs directly with Linux. Python later if a CTF needs it.",
                "Bash variables, loops, conditionals, functions",
                "Bash scripting for automation", "Regular expressions",
                "Python fundamentals (data types, loops, functions)",
                "Python for security (requests, sockets, parsing)", "File I/O", "Error handling",
                "Using APIs with scripts", "Version control basics (Git)",
                "Combining scripts with cron for automation"));
        topics.add(new Definition("OS (Windows-focused)",
                "Build on your own SMB signing finding instead of starting cold.",
                "NTFS file system & permissions", "Windows processes & services",
                "Windows Registry", "Active Directory basics (domains, OUs, GPOs)",
                "Windows authentication (Kerberos, NTLM)", "SMB/RPC/NetBIOS",
                "Windows Event Logs", "User account control & privilege levels",
                "Windows networking basics", "Group Policy",
                "Built-in security features (Windows Defender)", "Task Scheduler"));
        topics.add(new Definition("PowerShell",
                "Learn PowerShell from command discovery through safe, tested automation.",
                "PowerShell: editions, versions, and the command-line environment",
                "PowerShell: cmdlets, verbs, parameters, and Get-Help",
                "PowerShell: discover commands with Get-Command and Get-Member",
                "PowerShell: objects, properties, methods, and the pipeline",
                "PowerShell: variables, strings, arrays, and hashtables",
                "PowerShell: comparison, logical operators, and conditions",
                "PowerShell: loops, functions, and script scope",
                "PowerShell: parameters, validation, and reusable scripts",
                "PowerShell: modules, profiles, and importing commands",
                "PowerShell: filtering, sorting, selecting, and formatting objects",
                "PowerShell: work with files, paths, and permissions",
                "PowerShell: read and write text files safely",
                "PowerShell: import/export CSV, JSON, and XML",
                "PowerShell: error handling, streams, and logging",
                "PowerShell: command-line arguments and configuration",
                "PowerShell: query services, processes, scheduled tasks, and accounts",
                "PowerShell: inspect Windows Event Logs for defensive triage",
                "PowerShell: review Defender and Windows Firewall status",
                "PowerShell: execution policy, script signatures, and trust",
                "PowerShell: remoting concepts and safe administrative boundaries",
                "PowerShell: avoid storing passwords and tokens in scripts",
                "PowerShell: write and test a read-only system inventory script",
                "PowerShell: review changes and run scripts with least privilege"));
        topics.add(new Definition("Cloud",
                "Light pass — enough to recognize terms in job postings.",
                "What \"the cloud\" is (IaaS/PaaS/SaaS)", "Shared responsibility model",
                "AWS basics (EC2, S3, IAM)", "Azure basics (VMs, Storage, Entra ID)",
                "GCP basics (Compute Engine, Cloud Storage, IAM)",
                "Cloud networking basics (VPCs, subnets)",
                "Cloud identity & access management (IAM)", "Common cloud misconfigurations",
                "Cloud logging & monitoring basics",
                "Containers & virtualization basics (Docker intro)",
                "Cloud security tools overview"));
        topics.add(new Definition("CTFs",
                "picoCTF or TryHackMe CTF rooms — not HTB yet.",
                "Picking a platform (picoCTF, TryHackMe, OverTheWire)",
                "Web exploitation basics", "Cryptography challenges", "Forensics challenges",
                "Reverse engineering intro", "Binary exploitation intro", "OSINT challenges",
                "Steganography", "Writing up your own solves", "Reading others' write-ups"));
        topics.add(new Definition("Labs",
                "Treat this as graduation practice for steps 1-6 combined.",
                "Setting up a hypervisor (VirtualBox/VMware)",
                "Building a vulnerable VM lab (Metasploitable, DVWA)",
                "Network segmentation in a lab (pfSense)", "Packet capture & analysis (Wireshark)",
                "Using Kali Linux tools in a lab", "Active Directory lab setup",
                "Practicing exploitation safely", "Documenting lab findings",
                "Snapshot & revert practice",
                "PowerShell read-only system inventory in a Windows lab"));
        topics.add(new Definition("Cybersecurity Frameworks",
                "Recognize names and purposes, don't memorize.",
                "NIST Cybersecurity Framework (Identify, Protect, Detect, Respond, Recover)",
                "NIST 800-53 / 800-171 overview", "MITRE ATT&CK framework",
                "CIS Controls (v8)", "ISO 27001 overview", "PCI DSS overview", "OWASP Top 10",
                "Cyber Kill Chain", "Zero Trust Architecture basics",
                "Risk Management Framework (RMF) basics"));
        topics.add(new Definition("Choose a Domain",
                "Write down your reasoning — you'll want it for interviews.",
                "Research SOC Analyst role", "Research Network Security/Defense role",
                "Research Vulnerability Management role",
                "Research GRC (Governance, Risk, Compliance) role",
                "Research Incident Response role", "Research Penetration Testing role",
                "Research Cloud Security role", "Compare salary & demand per domain",
                "Talk to professionals in 1-2 domains", "Decide and document your reasoning"));
        topics.add(new Definition("Tools for That Domain",
                "Note which tools you actually enjoyed using.",
                "Identify top tools mentioned in job postings for your domain",
                "SIEM tools (Splunk, Wazuh, ELK)",
                "Vulnerability scanners (Nessus, OpenVAS, Qualys)",
                "Packet analysis tools (Wireshark, tcpdump)",
                "EDR/antivirus tools (CrowdStrike, Defender)",
                "Ticketing/SOAR tools overview", "Scripting tools specific to the domain",
                "Hands-on install & configuration practice",
                "Document what you tried and preferred"));
        topics.add(new Definition("Free Certifications for That Domain",
                "Free only, for now.",
                "ISC2 Certified in Cybersecurity (CC)", "Google Cybersecurity Certificate",
                "Cisco Introduction to Cybersecurity", "Microsoft SC-900 (free learning path)",
                "AWS Cloud Practitioner Essentials (free training)",
                "IBM Cybersecurity free courses", "Research domain-specific free certs",
                "Schedule and complete your chosen cert"));
        topics.add(new Definition("Post Achievements on LinkedIn",
                "Build your public trail before applying.",
                "Set up/optimize your LinkedIn profile",
                "Write a post for each certificate earned",
                "Write a post for each CTF/lab completed",
                "Include screenshots or write-up links",
                "Engage with cybersecurity community posts",
                "Connect with professionals in your chosen domain",
                "Set a consistency schedule (e.g. weekly)"));
        topics.add(new Definition("Apply for Jobs",
                "By now, every claim on your CV has proof behind it.",
                "Polish CV with projects & certs included",
                "Optimize LinkedIn headline & about section",
                "Apply weekly (set a target number)", "Tailor CV per application",
                "Prepare for technical interviews", "Prepare for behavioral interviews",
                "Follow up on applications", "Track applications in a spreadsheet"));
        List<String> learningOrder = Arrays.asList(
                "Networking", "Linux", "OS (Windows-focused)", "PowerShell",
                "Scripting", "Cybersecurity Frameworks", "Cloud", "Labs", "CTFs",
                "Choose a Domain", "Tools for That Domain",
                "Free Certifications for That Domain", "Post Achievements on LinkedIn",
                "Apply for Jobs");
        List<Definition> orderedTopics = new ArrayList<>();
        for (String name : learningOrder) {
            for (Definition topic : topics) {
                if (name.equals(topic.name)) {
                    orderedTopics.add(topic);
                    break;
                }
            }
        }
        for (Definition topic : topics) {
            if (!orderedTopics.contains(topic)) orderedTopics.add(topic);
        }
        return Collections.unmodifiableList(orderedTopics);
    }

    static String targetNameForPreviousTopic(String name) {
        if ("Computer & IT Fundamentals".equals(name)) return "Linux";
        if ("Operating Systems & Command Line".equals(name)
                || "Identity & Access Basics".equals(name)) return "OS (Windows-focused)";
        if ("Networking Fundamentals".equals(name)) return "Networking";
        if ("Programming & Automation".equals(name)) return "Scripting";
        if ("Cybersecurity Fundamentals".equals(name)) return "Cybersecurity Frameworks";
        if ("Secure Systems & Applications".equals(name)
                || "Monitoring & Incident Response".equals(name)) {
            return "Tools for That Domain";
        }
        if ("Cloud & Modern IT Basics".equals(name)) return "Cloud";
        if ("Guided Labs & Projects".equals(name)) return "Labs";
        if ("Linux".equals(name) || "Networking".equals(name)
                || "Scripting".equals(name) || "OS (Windows-focused)".equals(name)
                || "PowerShell".equals(name)
                || "Cloud".equals(name) || "CTFs".equals(name) || "Labs".equals(name)
                || "Cybersecurity Frameworks".equals(name)
                || "Choose a Domain".equals(name) || "Tools for That Domain".equals(name)
                || "Free Certifications for That Domain".equals(name)
                || "Post Achievements on LinkedIn".equals(name)
                || "Apply for Jobs".equals(name)) return name;
        if ("Operating Systems".equals(name)) return "OS (Windows-focused)";
        if ("Cloud Basics".equals(name)) return "Cloud";
        if ("Identity".equals(name) || "Applications".equals(name)) {
            return "OS (Windows-focused)";
        }
        if ("Explore Roles".equals(name)) return "Choose a Domain";
        if ("Build Evidence".equals(name)) return "Labs";
        if ("Active Directory & Identity Security".equals(name)) {
            return "OS (Windows-focused)";
        }
        if ("Security Foundations".equals(name)
                || "Cryptography & PKI".equals(name)
                || "Threat Intelligence & Ethical OSINT".equals(name)
                || "Governance, Risk, Privacy & Resilience".equals(name)) {
            return "Cybersecurity Frameworks";
        }
        if ("Web & API Security".equals(name)
                || "Vulnerability Management & Secure Testing".equals(name)
                || "Secure Software & DevSecOps".equals(name)
                || "Security Operations & SIEM".equals(name)
                || "Incident Response & Digital Forensics".equals(name)) {
            return "Tools for That Domain";
        }
        if ("Containers & Kubernetes Security".equals(name)) return "Cloud";
        return null;
    }
}
