%global debug_package %{nil}
%global __os_install_post %{nil}
%global _build_id_links none

Name:           neardrop
Version:        %{ver}
Release:        %{rel}
Summary:        AirDrop-style file sharing between Android and your PC over Wi-Fi
License:        GPL-3.0-or-later
URL:            https://github.com/neroxx08/NearDrop
BuildArch:      noarch
AutoReqProv:    no
Requires:       python3 >= 3.11
Recommends:     openssl
Recommends:     curl
Suggests:       owly
Suggests:       dms

%description
NearDrop lets a PC and Android phones send files, photos and folders to each
other over the local Wi-Fi. Version 2.0 adds Apple AirDrop (iPhone, iPad, Mac)
through AWDL: on Linux with Owly's radio service, on Windows with NekoDrop's.
This package contains the background service (neardropd), the CLI
(neardropctl), a systemd user unit, the DMS/Dux 2.x widget files and
neardrop-widget-install to add the widget for the current user.

%prep
# no sources to unpack

%install
rm -rf %{buildroot}
mkdir -p %{buildroot}
cp -a %{pkgroot}/. %{buildroot}/
find %{buildroot} -name __pycache__ -type d -prune -exec rm -rf {} +

%files
/usr/bin/neardropd
/usr/bin/neardropctl
/usr/bin/neardrop-widget-install
/usr/lib/neardrop
/usr/lib/systemd/user/neardropd.service
/usr/share/doc/neardrop

%changelog
* Sun Dec 27 2026 NearDrop contributors - 2.0.0-0.1.beta1
- 2.0.0-beta.1: AirDrop (iPhone, iPad, Mac) on Linux with the Owly radio,
  AirDrop on Windows with NekoDrop's radio, plus the NearDrop protocol.
